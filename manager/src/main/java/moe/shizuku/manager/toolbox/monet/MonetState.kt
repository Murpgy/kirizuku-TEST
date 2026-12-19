package moe.shizuku.manager.toolbox.monet

import android.app.WallpaperManager
import android.content.Context
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moe.shizuku.manager.utils.ShizukuShell
import moe.shizuku.manager.utils.ShizukuStateMachine

internal sealed interface CurrentSetting {
    data object Reading : CurrentSetting

    data object Unavailable : CurrentSetting

    data class Known(val setting: OverlaySetting) : CurrentSetting
}

/** The answer to the last thing asked for, shown under the buttons until the next. */
internal sealed interface MonetNotice {
    data class Applying(val outcome: ApplyOutcome) : MonetNotice

    data class Wallpaper(val seed: WallpaperSeed) : MonetNotice
}

/** Material's baseline purple, until the setting or the user names another. */
private val DefaultSeed = SeedColor.of(0x6750A4)

private const val HEX_DIGITS = 6

/** Below a full turn, which is hue 0 again and outside [Hsv]. */
internal const val HUE_MAX = 359f

@Stable
internal class MonetState(private val context: Context, private val scope: CoroutineScope) {
    var running by mutableStateOf(ShizukuStateMachine.isRunning())
        private set

    var current by mutableStateOf<CurrentSetting>(CurrentSetting.Reading)
        private set

    var seed by mutableStateOf(DefaultSeed)
        private set

    /** Held apart from [seed] so a grey, which has no hue of its own, keeps the hue the slider was at. */
    var hsv by mutableStateOf(DefaultSeed.toHsv())
        private set

    var hexField by mutableStateOf(DefaultSeed.hex)
        private set

    var style by mutableStateOf(ThemeStyle.TONAL_SPOT)
        private set

    var busy by mutableStateOf(false)
        private set

    var notice by mutableStateOf<MonetNotice?>(null)
        private set

    /** Once the user has picked anything, a read no longer moves the picker to what is applied. */
    private var edited = false

    val hexValid: Boolean
        get() = SeedColor.parse(hexField) != null

    fun refresh() {
        scope.launch {
            val read = withContext(Dispatchers.IO) { readCurrent() }
            running = read != null
            current = read ?: CurrentSetting.Unavailable
            startFrom(current)
        }
    }

    fun onHexChange(input: String) {
        edited = true
        hexField = input.filter(::isHexDigit).take(HEX_DIGITS).uppercase()
        SeedColor.parse(hexField)?.let {
            seed = it
            hsv = it.toHsv()
        }
    }

    fun onHueChange(hue: Float) = onHsvChange(hsv.copy(hue = hue.coerceIn(0f, HUE_MAX)))

    fun onSaturationChange(saturation: Float) = onHsvChange(hsv.copy(saturation = saturation.coerceIn(0f, 1f)))

    fun onStyleChange(next: ThemeStyle) {
        edited = true
        style = next
    }

    fun apply(source: MonetSource) {
        if (busy) return
        busy = true
        notice = null
        scope.launch {
            val outcome =
                withContext(Dispatchers.IO) {
                    if (ShizukuStateMachine.update() != RUNNING) {
                        null
                    } else {
                        MonetSystem.apply(ShizukuShell, source, Instant.now().epochSecond)
                    }
                }
            busy = false
            running = outcome != null
            if (outcome == null) return@launch
            notice = MonetNotice.Applying(outcome)
            current =
                when (outcome) {
                    is ApplyOutcome.Applied -> CurrentSetting.Known(outcome.setting)
                    is ApplyOutcome.NotConfirmed ->
                        outcome.setting?.let { CurrentSetting.Known(it) } ?: CurrentSetting.Unavailable
                    ApplyOutcome.WriteFailed -> current
                }
        }
    }

    fun fromWallpaper() {
        if (busy) return
        busy = true
        notice = null
        scope.launch {
            val found =
                withContext(Dispatchers.IO) { MonetSystem.wallpaperSeed(systemWallpaperArgb(context), ShizukuShell) }
            busy = false
            notice = MonetNotice.Wallpaper(found)
            if (found is WallpaperSeed.Found) {
                edited = true
                pick(found.seed)
            }
        }
    }

    private fun startFrom(read: CurrentSetting) {
        val preset = ((read as? CurrentSetting.Known)?.setting as? OverlaySetting.Preset)
        if (edited || preset == null) return
        pick(preset.seed)
        preset.style?.let { style = it }
    }

    private fun onHsvChange(next: Hsv) {
        edited = true
        hsv = next
        seed = SeedColor.fromHsv(next)
        hexField = seed.hex
    }

    private fun pick(next: SeedColor) {
        seed = next
        hsv = next.toHsv()
        hexField = next.hex
    }
}

/** Null when Shizuku is not running. */
internal fun readCurrent(): CurrentSetting? {
    if (ShizukuStateMachine.update() != RUNNING) return null
    return MonetSystem.read(ShizukuShell)?.let { CurrentSetting.Known(it) } ?: CurrentSetting.Unavailable
}

/** HyperOS can leave this out; [MonetSystem.wallpaperSeed] then asks the MIUI wallpaper service. */
internal fun systemWallpaperArgb(context: Context): Int? =
    WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)?.primaryColor?.toArgb()

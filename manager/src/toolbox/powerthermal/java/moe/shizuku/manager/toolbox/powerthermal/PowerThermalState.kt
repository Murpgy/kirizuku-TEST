package moe.shizuku.manager.toolbox.powerthermal

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moe.shizuku.manager.ShizukuSettings
import moe.shizuku.manager.utils.ShizukuShell
import moe.shizuku.manager.utils.ShizukuStateMachine

/** The WebUI's auto-refresh; one shell round trip each, and only while the page is in front. */
internal val RefreshInterval = 2.seconds

internal sealed interface TelemetryRead {
    data object Loading : TelemetryRead

    data object NoShizuku : TelemetryRead

    data object Failed : TelemetryRead

    data class Known(val telemetry: Telemetry) : TelemetryRead
}

internal sealed interface PowerNotice {
    data class Mode(val outcome: ModeOutcome) : PowerNotice

    data class Sconfig(val outcome: SconfigOutcome) : PowerNotice
}

@Stable
internal class PowerThermalState(private val scope: CoroutineScope) {
    var read by mutableStateOf<TelemetryRead>(TelemetryRead.Loading)
        private set

    var busy by mutableStateOf(false)
        private set

    var notice by mutableStateOf<PowerNotice?>(null)
        private set

    var sconfigField by mutableStateOf("")

    var gpsOnlyLocation by mutableStateOf(ShizukuSettings.getSaverGpsOnlyLocation())
        private set

    var stickySaver by mutableStateOf(ShizukuSettings.getSaverSticky())
        private set

    fun applyGpsOnlyLocation(on: Boolean) {
        ShizukuSettings.setSaverGpsOnlyLocation(on)
        gpsOnlyLocation = on
    }

    fun applyStickySaver(on: Boolean) {
        ShizukuSettings.setSaverSticky(on)
        stickySaver = on
    }

    val telemetry: Telemetry?
        get() = (read as? TelemetryRead.Known)?.telemetry

    suspend fun refresh() {
        read = withContext(Dispatchers.IO) { readTelemetry() }
        if (sconfigField.isEmpty()) telemetry?.sconfig?.let { sconfigField = it.toString() }
    }

    fun applyMode(mode: PowerMode) = act { shellUp ->
        if (shellUp) PowerSystem.applyMode(ShizukuShell, mode, gpsOnlyLocation, stickySaver)
        val after = readTelemetry()
        after to PowerNotice.Mode(modeOutcome(mode, (after as? TelemetryRead.Known)?.telemetry))
    }

    fun applySconfig() {
        val value = parseSconfig(sconfigField) ?: return
        act { shellUp ->
            val written = shellUp && PowerSystem.writeSconfig(ShizukuShell, value)
            val after = readTelemetry()
            after to PowerNotice.Sconfig(sconfigOutcome(value, written, (after as? TelemetryRead.Known)?.telemetry))
        }
    }

    /** One action at a time; [work] runs off the main thread and hands back the read after it and what to say. */
    private fun act(work: (shellUp: Boolean) -> Pair<TelemetryRead, PowerNotice>) {
        if (busy) return
        busy = true
        notice = null
        scope.launch {
            val (after, said) = withContext(Dispatchers.IO) { work(ShizukuStateMachine.update() == RUNNING) }
            read = after
            notice = said
            busy = false
        }
    }
}

internal fun readTelemetry(): TelemetryRead {
    if (ShizukuStateMachine.update() != RUNNING) return TelemetryRead.NoShizuku
    return PowerSystem.read(ShizukuShell, readCpufreqLines())?.let { TelemetryRead.Known(it) } ?: TelemetryRead.Failed
}

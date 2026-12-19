package moe.shizuku.manager.toolbox.monet

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import moe.shizuku.manager.R
import moe.shizuku.manager.ui.component.BarNavigation
import moe.shizuku.manager.ui.component.BarTitle
import moe.shizuku.manager.ui.component.Note
import moe.shizuku.manager.ui.component.PillButton
import moe.shizuku.manager.ui.component.PillButtonQuiet
import moe.shizuku.manager.ui.component.ScreenTopBar
import moe.shizuku.manager.ui.component.ScrollingList
import moe.shizuku.manager.ui.component.SectionTitle
import moe.shizuku.manager.ui.component.SegmentedCard
import moe.shizuku.manager.ui.component.SegmentedListItem

private const val HALF_LUMINANCE = 0.5f

private val AppliedSwatchSize = 24.dp

private val SeedSwatchSize = 48.dp

/**
 * The system palette's seed and style, written to the setting SystemUI colours itself from; a native take on the
 * monet-manager module. Every write is read back before it is called applied.
 */
@Composable
fun MonetScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state = remember { MonetState(context, scope) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { state.refresh() }
    // Covers light, dark and black themes alike, whichever the setting or the system chose.
    val dark = MaterialTheme.colorScheme.background.luminance() < HALF_LUMINANCE

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenTopBar(BarTitle.Text(stringResource(R.string.monet_title)), navigation = BarNavigation.Back(onBack))

        ScrollingList(bottomPadding = 0.dp, modifier = Modifier.fillMaxWidth().weight(1f)) {
            item {
                Note(
                    text =
                        stringResource(
                            if (state.running) R.string.monet_description else R.string.display_needs_shizuku
                        ),
                    error = !state.running,
                )
            }
            item { AppliedCard(state.current) }
            item { SeedCard(state) }
            item { SectionTitle(stringResource(R.string.monet_style)) }
            item { StyleGrid(state.seed, state.style, dark, state::onStyleChange) }
            item { Actions(state) }
            state.notice?.let { notice -> item { NoticeNote(notice) } }
        }
    }
}

@Composable
private fun AppliedCard(current: CurrentSetting) {
    val preset = ((current as? CurrentSetting.Known)?.setting as? OverlaySetting.Preset)
    SegmentedCard {
        SegmentedListItem(
            headlineContent = { Text(stringResource(R.string.monet_applied_now)) },
            supportingContent = { Text(currentText(current)) },
            leadingContent = preset?.let { { Swatch(it.seed, AppliedSwatchSize) } },
        )
    }
}

@Composable
private fun currentText(current: CurrentSetting): String =
    when (current) {
        CurrentSetting.Reading -> stringResource(R.string.monet_applied_reading)
        CurrentSetting.Unavailable -> stringResource(R.string.monet_applied_unavailable)
        is CurrentSetting.Known ->
            when (val setting = current.setting) {
                OverlaySetting.Absent -> stringResource(R.string.monet_applied_absent)
                is OverlaySetting.Preset ->
                    setting.style?.let {
                        stringResource(R.string.monet_applied_preset, setting.seed.hex, stringResource(it.labelRes()))
                    } ?: stringResource(R.string.monet_applied_preset_no_style, setting.seed.hex)
                is OverlaySetting.HomeWallpaper ->
                    setting.style?.let {
                        stringResource(R.string.monet_applied_wallpaper, stringResource(it.labelRes()))
                    } ?: stringResource(R.string.monet_applied_wallpaper_no_style)
                is OverlaySetting.Unreadable -> stringResource(R.string.monet_applied_unreadable, setting.raw)
            }
    }

@Composable
private fun SeedCard(state: MonetState) {
    SegmentedCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Swatch(state.seed, SeedSwatchSize)
                OutlinedTextField(
                    value = state.hexField,
                    onValueChange = state::onHexChange,
                    modifier = Modifier.weight(1f),
                    label = { Text(stringResource(R.string.monet_seed)) },
                    prefix = { Text("#") },
                    singleLine = true,
                    isError = !state.hexValid,
                    supportingText = {
                        Text(
                            stringResource(
                                if (state.hexValid) R.string.settings_accent_custom_hint
                                else R.string.settings_accent_custom_invalid
                            )
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                )
            }
            LabeledSlider(stringResource(R.string.monet_hue), state.hsv.hue, 0f..HUE_MAX, state::onHueChange)
            LabeledSlider(stringResource(R.string.monet_saturation), state.hsv.saturation, 0f..1f) {
                state.onSaturationChange(it)
            }
            PillButtonQuiet(onClick = state::fromWallpaper, enabled = !state.busy) {
                Text(stringResource(R.string.monet_from_wallpaper))
            }
        }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    val sliderState = remember(range) { SliderState(value = value, trackRange = range) }
    // The value also moves from the hex field and the wallpaper, not only from a drag.
    LaunchedEffect(value) { sliderState.value = value }
    Column {
        Text(text = label, style = MaterialTheme.typography.labelLarge)
        Slider(
            state = sliderState,
            onValueChange = {
                sliderState.value = it
                onValueChange(it)
            },
        )
    }
}

@Composable
private fun Swatch(seed: SeedColor, size: Dp) {
    Box(
        modifier =
            Modifier.size(size)
                .background(Color(seed.argb), CircleShape)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
    )
}

@Composable
private fun Actions(state: MonetState) {
    val enabled = state.running && !state.busy
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PillButton(
            onClick = { state.apply(MonetSource.Preset(state.seed, state.style)) },
            enabled = enabled && state.hexValid,
        ) {
            Text(stringResource(R.string.apply))
        }
        PillButtonQuiet(onClick = { state.apply(MonetSource.Wallpaper) }, enabled = enabled) {
            Text(stringResource(R.string.monet_use_wallpaper))
        }
    }
}

@Composable
private fun NoticeNote(notice: MonetNotice) {
    val (text, error) =
        when (notice) {
            is MonetNotice.Applying ->
                when (notice.outcome) {
                    is ApplyOutcome.Applied -> R.string.monet_applied to false
                    is ApplyOutcome.NotConfirmed -> R.string.monet_not_confirmed to true
                    ApplyOutcome.WriteFailed -> R.string.monet_write_failed to true
                }
            is MonetNotice.Wallpaper ->
                when (val seed = notice.seed) {
                    is WallpaperSeed.Found ->
                        when (seed.source) {
                            SYSTEM -> R.string.monet_wallpaper_system to false
                            MIUI -> R.string.monet_wallpaper_miui to false
                        }
                    WallpaperSeed.NotFound -> R.string.monet_wallpaper_none to true
                }
        }
    Note(text = stringResource(text), error = error)
}

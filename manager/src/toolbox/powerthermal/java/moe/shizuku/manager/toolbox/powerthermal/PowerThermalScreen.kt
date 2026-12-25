package moe.shizuku.manager.toolbox.powerthermal

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import moe.shizuku.manager.R
import moe.shizuku.manager.ui.component.BarNavigation
import moe.shizuku.manager.ui.component.BarTitle
import moe.shizuku.manager.ui.component.ChoiceRow
import moe.shizuku.manager.ui.component.Note
import moe.shizuku.manager.ui.component.PillButton
import moe.shizuku.manager.ui.component.ScreenTopBar
import moe.shizuku.manager.ui.component.ScrollingList
import moe.shizuku.manager.ui.component.SectionTitle
import moe.shizuku.manager.ui.component.SegmentedCard
import moe.shizuku.manager.ui.component.SegmentedColumn
import moe.shizuku.manager.ui.component.SegmentedColumnScope
import moe.shizuku.manager.ui.component.SegmentedListItem

private const val UNKNOWN = "—"

private const val PERCENT = 100f

/**
 * Android's and MIUI's power modes, and the frequency caps and temperatures behind throttling; a native take on the
 * power-thermal module. Reads again every [RefreshInterval] while the page is in front.
 */
@Composable
fun PowerThermalScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val state = remember { PowerThermalState(scope) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                state.refresh()
                delay(RefreshInterval)
            }
        }
    }
    val telemetry = state.telemetry

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenTopBar(
            BarTitle.Text(stringResource(R.string.power_thermal_title)),
            navigation = BarNavigation.Back(onBack),
        )

        ScrollingList(bottomPadding = 0.dp, modifier = Modifier.fillMaxWidth().weight(1f)) {
            item { ReadNote(state.read) }
            item { SectionTitle(stringResource(R.string.power_mode_title)) }
            item { Modes(telemetry?.activeMode, enabled = telemetry != null && !state.busy, state::applyMode) }
            item { SectionTitle(stringResource(R.string.power_saver_options_title)) }
            item { SaverOptions(state) }
            state.notice?.let { notice -> item { NoticeNote(notice) } }
            if (telemetry != null) {
                item { VerdictCard(telemetry.throttle) }
                item { Readings(telemetry) }
                item { SectionTitle(stringResource(R.string.power_clusters)) }
                item { Clusters(telemetry.clusters) }
                item { SectionTitle(stringResource(R.string.power_sconfig_title)) }
                item { Sconfig(state, telemetry) }
            }
        }
    }
}

@Composable
private fun ReadNote(read: TelemetryRead) {
    when (read) {
        TelemetryRead.Loading,
        is TelemetryRead.Known -> Note(stringResource(R.string.power_thermal_description))
        TelemetryRead.NoShizuku -> Note(stringResource(R.string.display_needs_shizuku), error = true)
        TelemetryRead.Failed -> Note(stringResource(R.string.power_read_failed), error = true)
    }
}

@StringRes
private fun PowerMode.labelRes(): Int =
    when (this) {
        SAVER -> R.string.power_mode_saver
        BALANCED -> R.string.power_mode_balanced
        PERFORMANCE -> R.string.power_mode_performance
        FIXED -> R.string.power_mode_fixed
    }

@StringRes
private fun PowerMode.summaryRes(): Int =
    when (this) {
        SAVER -> R.string.power_mode_saver_summary
        BALANCED -> R.string.power_mode_balanced_summary
        PERFORMANCE -> R.string.power_mode_performance_summary
        FIXED -> R.string.power_mode_fixed_summary
    }

@Composable
private fun Modes(active: PowerMode?, enabled: Boolean, onSelect: (PowerMode) -> Unit) {
    SegmentedColumn {
        PowerMode.entries.forEach { mode ->
            item {
                ChoiceRow(
                    selected = mode == active,
                    label = stringResource(mode.labelRes()),
                    onClick = { onSelect(mode) },
                    supporting = stringResource(mode.summaryRes()),
                    enabled = enabled,
                )
            }
        }
    }
}

@Composable
private fun NoticeNote(notice: PowerNotice) {
    when (notice) {
        is PowerNotice.Mode ->
            when (val outcome = notice.outcome) {
                ModeOutcome.Applied -> Note(stringResource(R.string.power_mode_applied))
                is ModeOutcome.NotConfirmed ->
                    Note(
                        stringResource(R.string.power_mode_not_confirmed, stringResource(outcome.active.labelRes())),
                        error = true,
                    )
                ModeOutcome.Unreadable -> Note(stringResource(R.string.power_mode_unreadable), error = true)
            }
        is PowerNotice.Sconfig ->
            when (val outcome = notice.outcome) {
                SconfigOutcome.Applied -> Note(stringResource(R.string.power_sconfig_applied))
                is SconfigOutcome.NotConfirmed ->
                    Note(
                        stringResource(R.string.power_sconfig_not_confirmed, outcome.read?.toString() ?: UNKNOWN),
                        error = true,
                    )
                SconfigOutcome.WriteFailed -> Note(stringResource(R.string.power_sconfig_failed), error = true)
            }
    }
}

@Composable
private fun VerdictCard(verdict: ThrottleVerdict) {
    val (title, detail) =
        when (verdict) {
            ThrottleVerdict.None ->
                stringResource(R.string.power_throttle_none) to stringResource(R.string.power_throttle_none_detail)
            is ThrottleVerdict.MiThermald ->
                stringResource(R.string.power_throttle_mi_thermald) to
                    stringResource(R.string.power_throttle_mi_thermald_detail, verdict.worstCapPercent)
            is ThrottleVerdict.AndroidHal ->
                stringResource(R.string.power_throttle_hal) to
                    (verdict.worstCapPercent?.let {
                        stringResource(R.string.power_throttle_hal_detail_cap, verdict.thermalStatus, it)
                    } ?: stringResource(R.string.power_throttle_hal_detail, verdict.thermalStatus))
        }
    SegmentedCard(
        color =
            if (verdict == ThrottleVerdict.None) {
                MaterialTheme.colorScheme.surfaceContainerHigh
            } else {
                MaterialTheme.colorScheme.errorContainer
            }
    ) {
        SegmentedListItem(headlineContent = { Text(title) }, supportingContent = { Text(detail) })
    }
}

@Composable
private fun Readings(telemetry: Telemetry) {
    val celsius = { value: Double? -> value?.let { "%.1f °C".format(it) } ?: UNKNOWN }
    val battery =
        listOfNotNull(
                celsius(telemetry.batteryTempC),
                telemetry.batteryLevel?.let { "$it%" },
                stringResource(R.string.device_charging).takeIf { telemetry.charging },
            )
            .joinToString(", ")
    val privilege =
        when (val uid = telemetry.uid) {
            null -> UNKNOWN
            0 -> stringResource(R.string.power_privilege_root)
            else -> stringResource(R.string.power_privilege_shell, uid)
        }
    SegmentedColumn {
        listOf(
                stringResource(R.string.power_board_temp) to celsius(telemetry.boardTempC),
                stringResource(R.string.battery) to battery,
                stringResource(R.string.power_thermal_status) to (telemetry.thermalStatus?.toString() ?: UNKNOWN),
                stringResource(R.string.power_sconfig) to (telemetry.sconfig?.toString() ?: UNKNOWN),
                stringResource(R.string.power_privilege) to privilege,
            )
            .forEach { (label, value) ->
                item { SegmentedListItem(headlineContent = { Text(label) }, trailingContent = { Text(value) }) }
            }
    }
}

@Composable
private fun clusterName(label: ClusterLabel): String =
    when (label) {
        ClusterLabel.Whole -> stringResource(R.string.device_cpu)
        ClusterLabel.Little -> stringResource(R.string.power_cluster_little)
        ClusterLabel.Big -> stringResource(R.string.power_cluster_big)
        ClusterLabel.Prime -> stringResource(R.string.power_cluster_prime)
        is ClusterLabel.Numbered -> stringResource(R.string.power_cluster_numbered, label.index)
    }

@Composable
private fun Clusters(clusters: List<CpuCluster>) {
    if (clusters.isEmpty()) {
        Note(stringResource(R.string.power_clusters_none))
        return
    }
    SegmentedColumn {
        clusters.forEach { cluster ->
            item {
                val cores =
                    listOfNotNull(cluster.cores.firstOrNull(), cluster.cores.lastOrNull()).distinct().joinToString("–")
                val head = listOfNotNull(clusterName(cluster.label), "cpu$cores", cluster.governor).joinToString(" · ")
                val cap = cluster.capPercent
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(head, style = MaterialTheme.typography.titleSmall)
                    Text(
                        stringResource(
                            R.string.power_cluster_freq,
                            formatGhz(cluster.maxKhz),
                            formatGhz(cluster.hwMaxKhz),
                            cap?.toString() ?: UNKNOWN,
                            formatGhz(cluster.curKhz),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LinearProgressIndicator(
                        progress = { (cap ?: 0) / PERCENT },
                        modifier = Modifier.fillMaxWidth(),
                        color =
                            if (cap != null && cap < CAP_THRESHOLD_PERCENT) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                    )
                }
            }
        }
    }
}

@Composable
private fun Sconfig(state: PowerThermalState, telemetry: Telemetry) {
    if (!telemetry.canWriteSysfs) {
        Note(stringResource(R.string.power_sconfig_read_only))
        return
    }
    val valid = parseSconfig(state.sconfigField) != null
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = state.sconfigField,
            onValueChange = { state.sconfigField = it.filter(Char::isDigit) },
            modifier = Modifier.weight(1f),
            label = { Text(stringResource(R.string.power_sconfig)) },
            singleLine = true,
            isError = !valid,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        PillButton(onClick = state::applySconfig, enabled = valid && !state.busy) {
            Text(stringResource(R.string.apply))
        }
    }
}


@Composable
private fun SegmentedColumnScope.SwitchRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    @StringRes title: Int,
    summary: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    item {
        SegmentedListItem(
            centerSlots = true,
            leadingContent = { Icon(icon, contentDescription = null) },
            headlineContent = { Text(stringResource(title)) },
            supportingContent = { Text(summary) },
            switchState = checked,
            onSwitchChange = onChange,
        )
    }
}

@Composable
private fun SaverOptions(state: PowerThermalState) {
    SegmentedColumn {
        SwitchRow(
            Icons.Outlined.MyLocation,
            R.string.power_saver_gps_only,
            stringResource(R.string.power_saver_gps_only_summary),
            state.gpsOnlyLocation,
            state::setGpsOnlyLocation,
        )
        SwitchRow(
            Icons.Outlined.BatteryChargingFull,
            R.string.power_saver_sticky,
            stringResource(R.string.power_saver_sticky_summary),
            state.stickySaver,
            state::setStickySaver,
        )
    }
}

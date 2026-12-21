@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package moe.shizuku.manager.toolbox.rotation

import android.content.Context
import android.content.pm.PackageInfo
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.ScreenLockLandscape
import androidx.compose.material.icons.outlined.ScreenLockPortrait
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moe.shizuku.manager.R
import moe.shizuku.manager.log.LabsEvent
import moe.shizuku.manager.log.Log
import moe.shizuku.manager.log.PackageName
import moe.shizuku.manager.manage.RotationMode
import moe.shizuku.manager.manage.RotationOverride
import moe.shizuku.manager.service.HidingWatchService
import moe.shizuku.manager.ui.component.AppAlertDialog
import moe.shizuku.manager.ui.component.AppIcon
import moe.shizuku.manager.ui.component.AppRowLine
import moe.shizuku.manager.ui.component.AppStatusChips
import moe.shizuku.manager.ui.component.BarNavigation
import moe.shizuku.manager.ui.component.BarSearchToggle
import moe.shizuku.manager.ui.component.BarSwitch
import moe.shizuku.manager.ui.component.BarTitle
import moe.shizuku.manager.ui.component.ChoiceRow
import moe.shizuku.manager.ui.component.EmptyMessage
import moe.shizuku.manager.ui.component.ListSearch
import moe.shizuku.manager.ui.component.LoadingMessage
import moe.shizuku.manager.ui.component.PillButtonQuiet
import moe.shizuku.manager.ui.component.ScreenTopBar
import moe.shizuku.manager.ui.component.ScrollingList
import moe.shizuku.manager.ui.component.SegmentedCard
import moe.shizuku.manager.ui.component.UserChipVisibility
import moe.shizuku.manager.ui.component.WatchDialogPanel
import moe.shizuku.manager.ui.component.appLabel
import moe.shizuku.manager.ui.filter.Clause
import moe.shizuku.manager.ui.filter.FieldId
import moe.shizuku.manager.ui.filter.FilterButton
import moe.shizuku.manager.ui.filter.FilterField
import moe.shizuku.manager.ui.filter.FilterPills
import moe.shizuku.manager.ui.filter.FilterSheet
import moe.shizuku.manager.ui.filter.ListFilter
import moe.shizuku.manager.ui.filter.ListFilterState
import moe.shizuku.manager.ui.filter.StoredForm
import moe.shizuku.manager.ui.filter.rememberListFilter
import moe.shizuku.manager.ui.screen.AppDisplayButton
import moe.shizuku.manager.ui.screen.AppSortState
import moe.shizuku.manager.ui.screen.GATE_OFF_ALPHA
import moe.shizuku.manager.ui.screen.KeepInPlaceSwitch
import moe.shizuku.manager.ui.screen.rememberAppSort
import moe.shizuku.manager.ui.screen.sortedForDisplay
import moe.shizuku.manager.ui.theme.LocalWatch
import moe.shizuku.manager.users.SharedApp
import moe.shizuku.manager.users.UserApps
import moe.shizuku.manager.users.ui.AlsoInNote
import moe.shizuku.manager.users.ui.PackageChangesEffect
import moe.shizuku.manager.users.ui.rowKey
import moe.shizuku.manager.utils.ShizukuStateMachine

private fun RotationMode.icon(): ImageVector =
    when (this) {
        OFF -> Icons.Outlined.Block
        AUTO -> Icons.Outlined.ScreenRotation
        PORTRAIT -> Icons.Outlined.ScreenLockPortrait
        LANDSCAPE -> Icons.Outlined.ScreenLockLandscape
    }

private val MODE_FIELD = FieldId("mode")

private val MODE_FORM = StoredForm.of(RotationMode.entries)

/** A package with no mode set is Off, as its row says. */
private fun modeField(modes: Map<String, RotationMode>): FilterField<PackageInfo, RotationMode> =
    FilterField(
        id = MODE_FIELD,
        label = R.string.rotation_mode_title,
        facet = { setOf(modes[it.packageName] ?: RotationMode.OFF) },
        stored = MODE_FORM,
        valueLabel = { stringResource(it.labelRes) },
        known = RotationMode.entries,
    )

private class RotationState(private val context: Context, private val scope: CoroutineScope) {
    /** One row per package: the mode is the package's, so a row stands for every user's copy. */
    private var shared by mutableStateOf<List<SharedApp>>(emptyList())
    val apps by derivedStateOf { shared.map { it.info } }
    val alsoIn by derivedStateOf { shared.associate { it.info.packageName to it.alsoIn } }
    var version by mutableIntStateOf(0)
    var modes by mutableStateOf<Map<String, RotationMode>>(emptyMap())
    /** [modes] as the page loaded: rows sort by it, so a change leaves its row under the finger. */
    var loadedModes by mutableStateOf<Map<String, RotationMode>>(emptyMap())
    var loading by mutableStateOf(true)
    var query by mutableStateOf("")
    var searchOpen by mutableStateOf(false)
    var picking by mutableStateOf<PackageInfo?>(null)
    var running by mutableStateOf(ShizukuStateMachine.isRunning())
    var gateOn by mutableStateOf(RotationOverride.isEnabled())

    suspend fun load() {
        loading = true
        shared = withContext(Dispatchers.IO) { UserApps.launchablePerPackage(context) }
        gateOn = withContext(Dispatchers.IO) { RotationOverride.isEnabled() }
        modes = withContext(Dispatchers.IO) { RotationOverride.modes() }
        loadedModes = modes
        running = ShizukuStateMachine.isRunning()
        loading = false
    }

    fun choose(packageName: String, mode: RotationMode) {
        picking = null
        if (!running || !gateOn) return
        scope.launch {
            val changed =
                withContext(Dispatchers.IO) {
                    runCatching { RotationOverride.setMode(packageName, mode) }.getOrDefault(false)
                }
            if (!changed) {
                Log.event(LabsEvent(ROTATION_MODE_FAILED, app = PackageName(packageName)))
                Toast.makeText(context, R.string.app_action_failed, Toast.LENGTH_SHORT).show()
            }
            // Without this a forced mode would look applied and do nothing until the next service pass.
            withContext(Dispatchers.IO) { HidingWatchService.refresh(context) }
            modes = withContext(Dispatchers.IO) { RotationOverride.modes() }
        }
    }

    /** The modes stay listed while off; this only decides whether the watch and overrides run. */
    fun setGate(checked: Boolean) {
        if (!running) return
        gateOn = checked
        scope.launch {
            val ok =
                withContext(Dispatchers.IO) { runCatching { RotationOverride.setEnabled(checked) }.getOrDefault(false) }
            withContext(Dispatchers.IO) { HidingWatchService.refresh(context) }
            modes = withContext(Dispatchers.IO) { RotationOverride.modes() }
            loadedModes = modes
            gateOn = withContext(Dispatchers.IO) { RotationOverride.isEnabled() }
            if (!ok) {
                Log.event(LabsEvent(ROTATION_SWITCH_FAILED))
                Toast.makeText(context, R.string.app_action_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }
}

/** Auto is the compat change from #210; an app targeting Android 16 can ignore it, hence the forced modes. */
@Composable
fun RotationScreen(bottomPadding: Dp, onBack: () -> Unit) {
    val context = LocalContext.current
    val pm = context.packageManager
    val scope = rememberCoroutineScope()
    val state = remember { RotationState(context, scope) }
    val sort = rememberAppSort("ROTATION")

    LaunchedEffect(state.version) { state.load() }
    PackageChangesEffect { state.version++ }

    val filter = rememberListFilter("ROTATION", listOf(modeField(state.modes)))

    val shown =
        remember(state.apps, state.modes, state.loadedModes, state.query, filter.value, sort.order, sort.keepInPlace) {
            val byState = state.apps.filter(filter::matches)
            val trimmed = state.query.trim()
            val searched =
                if (trimmed.isBlank()) {
                    byState
                } else {
                    byState.filter {
                        appLabel(pm, it).contains(trimmed, ignoreCase = true) ||
                            it.packageName.contains(trimmed, ignoreCase = true)
                    }
                }
            // Stable sorts: the chosen order, then (unless kept in place) the apps already set.
            val ordered = searched.sortedForDisplay(sort.order) { appLabel(pm, it) }
            if (sort.keepInPlace) ordered else ordered.sortedBy { it.packageName !in state.loadedModes }
        }

    state.picking?.let { app -> ModePicker(state, app) }

    val contentAlpha = if (state.gateOn) 1f else GATE_OFF_ALPHA

    Column(modifier = Modifier.fillMaxSize()) {
        RotationTopBar(state, sort, filter, onBack)

        if (!LocalWatch.current) {
            Text(
                text = stringResource(R.string.rotation_note),
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        FilterPills(filter, Modifier.alpha(contentAlpha), enabled = state.gateOn)
        ListSearch(
            query = state.query,
            onQueryChange = { state.query = it },
            hint = stringResource(R.string.search_apps),
            watchOpen = state.searchOpen,
            modifier = Modifier.alpha(contentAlpha),
            enabled = state.gateOn,
        )

        ScrollingList(
            bottomPadding = bottomPadding,
            modifier = Modifier.fillMaxWidth().weight(1f).alpha(contentAlpha),
            contentPadding =
                PaddingValues(
                    start = 16.dp,
                    top = 4.dp,
                    end = 16.dp,
                    bottom = bottomPadding,
                ),
            overlay = {
                when {
                    state.loading -> LoadingMessage()
                    shown.isEmpty() -> EmptyMessage(stringResource(emptyRotationRes(state, filter.value)))
                }
            },
        ) {
            items(shown, key = { it.rowKey() }) { pi -> RotationRow(state, pi) }
        }
    }

    FilterSheet(filter, state.apps)
}

@Composable
private fun ModePicker(state: RotationState, app: PackageInfo) {
    val pm = LocalContext.current.packageManager
    val current = state.modes[app.packageName] ?: RotationMode.OFF
    val choices: @Composable () -> Unit = {
        RotationMode.entries.forEach { option ->
            ChoiceRow(
                selected = current == option,
                label = stringResource(option.labelRes),
                supporting = stringResource(option.noteRes),
                onClick = { state.choose(app.packageName, option) },
            )
        }
    }
    if (LocalWatch.current) {
        WatchDialogPanel(
            title = stringResource(R.string.rotation_mode_title),
            onDismiss = { state.picking = null },
        ) {
            Text(appLabel(pm, app), style = MaterialTheme.typography.titleSmall)
            choices()
        }
        return
    }
    AppAlertDialog(
        onDismissRequest = { state.picking = null },
        title = { Text(stringResource(R.string.rotation_mode_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    appLabel(pm, app),
                    style = MaterialTheme.typography.titleSmall,
                )
                choices()
            }
        },
        confirmButton = {
            PillButtonQuiet(onClick = { state.picking = null }) {
                Text(stringResource(android.R.string.cancel))
            }
        },
    )
}

@Composable
private fun RotationTopBar(
    state: RotationState,
    sort: AppSortState,
    filter: ListFilterState<PackageInfo>,
    onBack: () -> Unit,
) {
    val watch = LocalWatch.current
    ScreenTopBar(
        BarTitle.Text(
            stringResource(R.string.rotation),
            if (state.gateOn) {
                stringResource(R.string.rotation_count, state.modes.size)
            } else {
                stringResource(R.string.rotation_gate_off, state.modes.size)
            },
        ),
        navigation = BarNavigation.Back(onBack),
        watchSearch =
            BarSearchToggle(
                open = state.searchOpen,
                onOpenChange = {
                    state.searchOpen = it
                    if (!it) state.query = ""
                },
                contentDescription = stringResource(R.string.search_apps),
            ),
        switch = BarSwitch(state.gateOn, state::setGate, enabled = state.running),
        filter = { FilterButton(filter, enabled = state.gateOn) },
        display = if (watch) null else ({ AppDisplayButton(sort) { KeepInPlaceSwitch(sort) } }),
    )
}

@Composable
private fun RotationRow(state: RotationState, pi: PackageInfo) {
    val pm = LocalContext.current.packageManager
    val mode = state.modes[pi.packageName] ?: RotationMode.OFF
    SegmentedCard {
        ListItem(
            onClick = { state.picking = pi },
            enabled = state.running && state.gateOn,
            leadingContent = { AppIcon(pi) },
            supportingContent = {
                Column {
                    AppRowLine(pi.packageName) {
                        AppStatusChips(pi, hidden = false, userChip = UserChipVisibility.Hide)
                    }
                    AlsoInNote(state.alsoIn[pi.packageName].orEmpty())
                }
            },
            trailingContent = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = mode.icon(),
                        contentDescription = stringResource(mode.labelRes),
                        tint =
                            if (mode == OFF) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        Icons.Filled.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            verticalAlignment = Alignment.CenterVertically,
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        ) {
            Text(appLabel(pm, pi))
        }
    }
}

@StringRes
private fun emptyRotationRes(state: RotationState, filter: ListFilter): Int =
    when {
        !state.running -> R.string.rotation_needs_shizuku
        state.query.isNotBlank() -> R.string.apps_no_match
        filter.clauses[MODE_FIELD] == Clause(IS_NOT, setOf(MODE_FORM.write(RotationMode.OFF))) ->
            R.string.rotation_empty
        filter.clauses.isNotEmpty() -> R.string.apps_filter_empty
        else -> R.string.apps_empty
    }

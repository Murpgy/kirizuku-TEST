package moe.shizuku.manager.ui.screen

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moe.shizuku.manager.R
import moe.shizuku.manager.manage.ForceDark
import moe.shizuku.manager.manage.ForceDarkHold
import moe.shizuku.manager.manage.ForceDarkMethod
import moe.shizuku.manager.service.HidingWatchService
import moe.shizuku.manager.ui.component.AppIcon
import moe.shizuku.manager.ui.component.AppRowLine
import moe.shizuku.manager.ui.component.AppStatusChips
import moe.shizuku.manager.ui.component.BarNavigation
import moe.shizuku.manager.ui.component.BarSearchToggle
import moe.shizuku.manager.ui.component.BarTitle
import moe.shizuku.manager.ui.component.EmptyMessage
import moe.shizuku.manager.ui.component.ExpressiveSwitch
import moe.shizuku.manager.ui.component.ListSearch
import moe.shizuku.manager.ui.component.LoadingMessage
import moe.shizuku.manager.ui.component.MainSwitchBar
import moe.shizuku.manager.ui.component.ScreenTopBar
import moe.shizuku.manager.ui.component.ScrollingList
import moe.shizuku.manager.ui.component.SegmentedCard
import moe.shizuku.manager.ui.component.SegmentedChoice
import moe.shizuku.manager.ui.component.appLabel
import moe.shizuku.manager.ui.filter.FilterButton
import moe.shizuku.manager.ui.filter.FilterPills
import moe.shizuku.manager.ui.filter.FilterSheet
import moe.shizuku.manager.ui.filter.ListFilterState
import moe.shizuku.manager.ui.filter.Switched
import moe.shizuku.manager.ui.filter.rememberListFilter
import moe.shizuku.manager.ui.filter.showsOnly
import moe.shizuku.manager.ui.filter.stateField
import moe.shizuku.manager.ui.theme.LocalWatch
import moe.shizuku.manager.users.SharedApp
import moe.shizuku.manager.users.UserApps
import moe.shizuku.manager.users.ui.AlsoInNote
import moe.shizuku.manager.users.ui.rowKey
import moe.shizuku.manager.utils.ShizukuStateMachine

@Stable
private class ForceDarkState(private val context: Context, private val scope: CoroutineScope) {
    /** One row per package: the setting is the package's, so a row stands for every user's copy. */
    private var shared by mutableStateOf<List<SharedApp>>(emptyList())
    val apps by derivedStateOf { shared.map { it.info } }
    val alsoIn by derivedStateOf { shared.associate { it.info.packageName to it.alsoIn } }
    var forced by mutableStateOf<Set<String>>(emptySet())
    var loading by mutableStateOf(true)
    var query by mutableStateOf("")
    var searchOpen by mutableStateOf(false)
    var version by mutableIntStateOf(0)
    var running by mutableStateOf(ShizukuStateMachine.isRunning())
    var gateOn by mutableStateOf(ForceDark.isEnabled())
    var method by mutableStateOf(ForceDark.method())
    var justToggled by mutableStateOf<String?>(null)

    fun openSearch(open: Boolean) {
        searchOpen = open
        if (!open) query = ""
    }

    suspend fun load() {
        loading = true
        shared = withContext(Dispatchers.IO) { UserApps.launchablePerPackage(context) }
        forced = withContext(Dispatchers.IO) { ForceDark.apps() }
        running = ShizukuStateMachine.isRunning()
        gateOn = ForceDark.isEnabled()
        method = ForceDark.method()
        // The watch may have stood down while Shizuku was away.
        if (ForceDark.hasWorkToDo()) {
            withContext(Dispatchers.IO) { HidingWatchService.refresh(context) }
        }
        loading = false
    }

    /** Closes the app too: the switches are read at launch, so a running app keeps the old answer. */
    fun toggle(packageName: String, wanted: Boolean) {
        forced = if (wanted) forced + packageName else forced - packageName
        justToggled = packageName
        val restart = running
        scope.launch {
            withContext(Dispatchers.IO) {
                ForceDark.setForced(packageName, wanted)
                if (restart) {
                    ForceDark.restart(packageName)
                    HidingWatchService.refresh(context)
                }
            }
        }
    }

    fun applyGate(checked: Boolean) {
        gateOn = checked
        scope.launch {
            withContext(Dispatchers.IO) {
                ForceDark.setEnabled(checked)
                // Restores the switches whether or not this app holds them.
                if (!checked) ForceDarkHold.restoreAlways()
                HidingWatchService.refresh(context)
            }
            version++
        }
    }

    fun applyMethod(chosen: ForceDarkMethod) {
        method = chosen
        scope.launch {
            withContext(Dispatchers.IO) {
                ForceDark.setMethod(chosen)
                if (chosen == ForceDarkMethod.SWITCHES) ForceDarkHold.restoreAlways()
                HidingWatchService.refresh(context)
            }
        }
    }
}

/** Stable sorts: the chosen order, then (unless kept in place) the apps already forced. */
private fun ForceDarkState.shownApps(
    sort: AppSortState,
    filter: ListFilterState<PackageInfo>,
    pm: PackageManager,
): List<PackageInfo> {
    val byState = apps.filter(filter::matches)
    val trimmed = query.trim()
    val searched =
        if (trimmed.isBlank()) {
            byState
        } else {
            byState.filter {
                appLabel(pm, it).contains(trimmed, ignoreCase = true) ||
                    it.packageName.contains(trimmed, ignoreCase = true)
            }
        }
    val ordered = searched.sortedForDisplay(sort.order) { appLabel(pm, it) }
    return if (sort.keepInPlace) ordered else ordered.sortedBy { it.packageName !in forced }
}

/** One switch per launchable app; toggling closes the app, which sits behind this screen. */
@Composable
fun ForceDarkScreen(bottomPadding: Dp, onBack: () -> Unit) {
    val context = LocalContext.current
    val pm = context.packageManager
    val scope = rememberCoroutineScope()
    val state = remember { ForceDarkState(context, scope) }
    val sort = rememberAppSort("FORCE_DARK")

    LaunchedEffect(state.version) { state.load() }

    val filter =
        rememberListFilter(
            "FORCE_DARK",
            listOf(
                stateField(R.string.force_dark_filter_not, R.string.force_dark_filter_forced) { pi: PackageInfo ->
                    pi.packageName in state.forced
                }
            ),
        )

    val shown =
        remember(state.apps, state.forced, state.query, filter.value, sort.order, sort.keepInPlace) {
            state.shownApps(sort, filter, pm)
        }

    val contentAlpha = if (state.gateOn) 1f else GATE_OFF_ALPHA

    Column(modifier = Modifier.fillMaxSize()) {
        ForceDarkTopBar(state, sort, filter, onBack)

        MainSwitchBar(
            stringResource(R.string.main_switch_use, stringResource(R.string.tab_force_dark)),
            checked = state.gateOn,
            onCheckedChange = state::applyGate,
        )

        SegmentedChoice(
            options = ForceDarkMethod.entries,
            selected = state.method,
            onSelect = state::applyMethod,
            label = { stringResource(it.labelRes()) },
        )
        Text(
            stringResource(state.method.detailRes()),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 4.dp),
        )

        FilterPills(filter, Modifier.alpha(contentAlpha), enabled = state.gateOn)
        ForceDarkSearch(state, contentAlpha)

        ScrollingList(
            bottomPadding = bottomPadding,
            modifier = Modifier.fillMaxSize().alpha(contentAlpha),
            overlay = {
                if (state.loading) {
                    LoadingMessage()
                } else if (shown.isEmpty()) {
                    EmptyMessage(
                        stringResource(
                            when {
                                !state.running -> R.string.apps_needs_shizuku
                                state.query.isNotBlank() -> R.string.apps_no_match
                                filter.value.showsOnly(Switched.ON) -> R.string.force_dark_empty
                                filter.value.clauses.isNotEmpty() -> R.string.apps_filter_empty
                                else -> R.string.apps_empty
                            }
                        )
                    )
                }
            },
        ) {
            items(shown, key = { it.rowKey() }) { pi -> ForceDarkRow(state, pi) }
        }
    }

    FilterSheet(filter, state.apps)
}

@Composable
private fun ForceDarkTopBar(
    state: ForceDarkState,
    sort: AppSortState,
    filter: ListFilterState<PackageInfo>,
    onBack: () -> Unit,
) {
    val watch = LocalWatch.current
    ScreenTopBar(
        BarTitle.Text(
            stringResource(R.string.tab_force_dark),
            if (state.gateOn) {
                stringResource(R.string.force_dark_count, state.forced.size)
            } else {
                stringResource(if (watch) R.string.off else R.string.force_dark_gate_disabled)
            },
        ),
        navigation = BarNavigation.Back(onBack),
        watchSearch =
            BarSearchToggle(state.searchOpen, state::openSearch, stringResource(R.string.search_apps), state.gateOn),
        filter = { FilterButton(filter, enabled = state.gateOn) },
        display = if (watch) null else ({ AppDisplayButton(sort) { KeepInPlaceSwitch(sort) } }),
    )
}

@Composable
private fun ForceDarkSearch(state: ForceDarkState, contentAlpha: Float) {
    ListSearch(
        query = state.query,
        onQueryChange = { state.query = it },
        hint = stringResource(R.string.search_apps),
        watchOpen = state.searchOpen,
        enabled = state.gateOn,
        modifier = Modifier.alpha(contentAlpha),
    )
}

@Composable
private fun ForceDarkRow(state: ForceDarkState, pi: PackageInfo) {
    val pm = LocalContext.current.packageManager
    SegmentedCard {
        ListItem(
            leadingContent = { AppIcon(pi) },
            content = { Text(appLabel(pm, pi)) },
            supportingContent = {
                Column {
                    AppRowLine(
                        text =
                            if (state.justToggled == pi.packageName) {
                                stringResource(R.string.force_dark_toggled)
                            } else {
                                pi.packageName
                            }
                    ) {
                        AppStatusChips(pi, hidden = false)
                        ExpressiveSwitch(
                            checked = pi.packageName in state.forced,
                            enabled = state.running && state.gateOn,
                            onCheckedChange = { checked -> state.toggle(pi.packageName, checked) },
                        )
                    }
                    AlsoInNote(state.alsoIn[pi.packageName].orEmpty())
                }
            },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
    }
}

@StringRes
private fun ForceDarkMethod.labelRes(): Int =
    when (this) {
        SWITCHES -> R.string.force_dark_method_apps
        SYSTEM_THEME -> R.string.force_dark_method_phone
    }

@StringRes
private fun ForceDarkMethod.detailRes(): Int =
    when (this) {
        SWITCHES -> R.string.force_dark_method_apps_detail
        SYSTEM_THEME -> R.string.force_dark_method_phone_detail
    }

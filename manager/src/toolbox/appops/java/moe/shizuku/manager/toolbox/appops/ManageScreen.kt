package moe.shizuku.manager.toolbox.appops

import android.content.Context
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.Coffee
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.WifiTethering
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moe.shizuku.manager.R
import moe.shizuku.manager.manage.APP_OPS
import moe.shizuku.manager.manage.AppOpChoice
import moe.shizuku.manager.manage.AppOps
import moe.shizuku.manager.manage.OpMode
import moe.shizuku.manager.manage.PinnedApps
import moe.shizuku.manager.ui.component.AppAlertDialog
import moe.shizuku.manager.ui.component.AppIcon
import moe.shizuku.manager.ui.component.AppRowLine
import moe.shizuku.manager.ui.component.AppStatusChips
import moe.shizuku.manager.ui.component.BarNavigation
import moe.shizuku.manager.ui.component.BarSearchToggle
import moe.shizuku.manager.ui.component.BarTitle
import moe.shizuku.manager.ui.component.ChoiceRow
import moe.shizuku.manager.ui.component.ConfirmDialog
import moe.shizuku.manager.ui.component.DoneDialog
import moe.shizuku.manager.ui.component.EmptyMessage
import moe.shizuku.manager.ui.component.ListSearch
import moe.shizuku.manager.ui.component.LoadingMessage
import moe.shizuku.manager.ui.component.PillButton
import moe.shizuku.manager.ui.component.PillButtonQuiet
import moe.shizuku.manager.ui.component.PinAppButton
import moe.shizuku.manager.ui.component.ProgressDialog
import moe.shizuku.manager.ui.component.ScreenTopBar
import moe.shizuku.manager.ui.component.ScrollToTopButton
import moe.shizuku.manager.ui.component.SegmentedListItem
import moe.shizuku.manager.ui.component.appLabel
import moe.shizuku.manager.ui.filter.FilterButton
import moe.shizuku.manager.ui.filter.FilterPills
import moe.shizuku.manager.ui.filter.FilterSheet
import moe.shizuku.manager.ui.filter.ListFilter
import moe.shizuku.manager.ui.filter.ListFilterState
import moe.shizuku.manager.ui.filter.rememberListFilter
import moe.shizuku.manager.ui.screen.AppDetailScreen
import moe.shizuku.manager.ui.screen.AppDisplayButton
import moe.shizuku.manager.ui.screen.AppSortState
import moe.shizuku.manager.ui.screen.KIND_DEFAULT
import moe.shizuku.manager.ui.screen.kindField
import moe.shizuku.manager.ui.screen.rememberAppSort
import moe.shizuku.manager.ui.screen.sortedForDisplay
import moe.shizuku.manager.ui.selection.SelectionAction
import moe.shizuku.manager.ui.selection.SelectionActions
import moe.shizuku.manager.ui.selection.SelectionCard
import moe.shizuku.manager.ui.selection.SelectionState
import moe.shizuku.manager.ui.selection.SelectionTopBar
import moe.shizuku.manager.ui.selection.selectionClicks
import moe.shizuku.manager.users.AppCopy
import moe.shizuku.manager.users.InstalledPackages
import moe.shizuku.manager.users.UserApps
import moe.shizuku.manager.users.UserPackage
import moe.shizuku.manager.users.ui.PackageChangesEffect
import moe.shizuku.manager.users.ui.UserPackageSaver
import moe.shizuku.manager.users.ui.line
import moe.shizuku.manager.users.ui.ownUserDefault
import moe.shizuku.manager.users.ui.rememberUserField
import moe.shizuku.manager.users.ui.rowKey
import moe.shizuku.manager.utils.ShizukuStateMachine

private enum class ManageTab {
    APPS,
    OPS,
}

private data class BulkTarget(
    val app: UserPackage,
    val label: String,
)

private data class BulkRequest(
    val choice: AppOpChoice,
    val mode: OpMode,
    val targets: List<BulkTarget>,
)

private data class BulkOutcome(
    val app: UserPackage,
    val label: String,
    val changed: Boolean,
)

private data class BulkReport(
    val choice: AppOpChoice,
    val mode: OpMode,
    val outcomes: List<BulkOutcome>,
)

private sealed interface BulkState {
    data class Confirm(val request: BulkRequest) : BulkState

    data class Running(val request: BulkRequest, val completed: Int) : BulkState

    data class Finished(val report: BulkReport) : BulkState
}

private class ManageState(private val context: Context, private val scope: CoroutineScope) {
    /** Each row carries the user it was listed for: a removed copy has no uid to tell its user. */
    var apps by mutableStateOf<List<AppCopy>>(emptyList())
        private set

    var loading by mutableStateOf(true)
    var query by mutableStateOf("")
    var searchOpen by mutableStateOf(false)
    var version by mutableIntStateOf(0)
    // While selecting, rows pick apps and the batch editor applies one app op to the set.
    val selection = SelectionState<UserPackage>()
    var pinned by mutableStateOf(PinnedApps.all())
    var bulkPicker by mutableStateOf(false)
    var bulkState by mutableStateOf<BulkState?>(null)

    // So opening the screen twice does not read the list twice.
    private var loadedFor by mutableIntStateOf(-1)

    var launcherless by mutableStateOf(emptySet<String>())
    private var derivedFor by mutableIntStateOf(-1)

    suspend fun load() {
        if (loadedFor == version) return

        loading = true
        apps =
            withContext(Dispatchers.IO) {
                @Suppress("DEPRECATION") UserApps.installedCopies(context, PackageManager.MATCH_UNINSTALLED_PACKAGES)
            }
        loadedFor = version
        loading = false
    }

    suspend fun loadLauncherless() {
        val current = apps
        if (current.isEmpty()) {
            launcherless = emptySet()
            return
        }
        if (derivedFor == version) return
        launcherless = withContext(Dispatchers.IO) { InstalledPackages.launcherless(context, current.map { it.info }) }
        derivedFor = version
    }

    fun togglePin(app: UserPackage) {
        pinned = if (PinnedApps.toggle(app)) pinned + app else pinned - app
    }

    fun beginBulk(choice: AppOpChoice, mode: OpMode, shown: List<AppCopy>, label: (AppCopy) -> String) {
        bulkPicker = false
        val labels = shown.associate { it.app to label(it) }
        val targets =
            selection
                .targets(shown.map { it.app }, pinned)
                .map { app -> BulkTarget(app, labels[app] ?: app.packageName) }
                .sortedBy { it.label.lowercase() }
        if (targets.isNotEmpty()) {
            bulkState = BulkState.Confirm(BulkRequest(choice, mode, targets))
        }
    }

    fun applyBulk(request: BulkRequest) {
        if (request.targets.isEmpty()) return
        bulkState = BulkState.Running(request, 0)
        scope.launch {
            val outcomes = mutableListOf<BulkOutcome>()
            for (target in request.targets) {
                val changed =
                    withContext(Dispatchers.IO) {
                        runCatching { AppOps.setOp(target.app, request.choice.name, request.mode) }.getOrDefault(false)
                    }
                outcomes += BulkOutcome(target.app, target.label, changed)
                bulkState = BulkState.Running(request, outcomes.size)
            }
            selection.clear()
            bulkState = BulkState.Finished(BulkReport(request.choice, request.mode, outcomes))
        }
    }
}

/** One app op's mode in every app. */
private class OpAppsState(
    private val context: Context,
    private val scope: CoroutineScope,
    private val op: String,
) {
    var running by mutableStateOf(ShizukuStateMachine.isRunning())
        private set

    var loading by mutableStateOf(true)
        private set

    /** As last read from the device: the list is ordered by these, so a row stays put when its mode is changed. */
    var loadedModes by mutableStateOf<Map<UserPackage, OpMode>>(emptyMap())
        private set

    var query by mutableStateOf("")
    var searchOpen by mutableStateOf(false)

    private var modes by mutableStateOf<Map<UserPackage, OpMode>>(emptyMap())

    // The newest change asked of each app: an older one that fails must not undo it.
    private val latestRequest = mutableMapOf<UserPackage, Int>()

    fun modeOf(app: UserPackage): OpMode = modes[app] ?: OpMode.DEFAULT

    suspend fun load(apps: List<AppCopy>) {
        running = ShizukuStateMachine.isRunning()
        if (apps.isEmpty()) {
            loading = false
            return
        }
        loading = true
        val read =
            if (running) withContext(Dispatchers.IO) { AppOps.readOpModes(op, apps.map { it.app }) } else emptyMap()
        modes = read
        loadedModes = read
        loading = false
    }

    /** Shown at once, and put back if the device refuses it. */
    fun setMode(app: UserPackage, mode: OpMode) {
        val previous = modeOf(app)
        if (previous == mode) return
        val request = (latestRequest[app] ?: 0) + 1
        latestRequest[app] = request
        show(app, mode)
        scope.launch {
            val changed =
                withContext(Dispatchers.IO) { runCatching { AppOps.setOp(app, op, mode) }.getOrDefault(false) }
            if (!changed && latestRequest[app] == request) {
                show(app, previous)
                Toast.makeText(context, R.string.app_action_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun show(app: UserPackage, mode: OpMode) {
        modes = if (mode == OpMode.DEFAULT) modes - app else modes + (app to mode)
    }
}

/**
 * Every installed app, from the local package manager so it works with Shizuku stopped; only changes need the server.
 */
@Composable
fun ManageScreen(
    bottomPadding: Dp,
    onBack: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val pm = context.packageManager
    val scope = rememberCoroutineScope()
    val state = remember { ManageState(context, scope) }
    val sort = rememberAppSort("APP_OPS")
    var tab by rememberSaveable { mutableStateOf(ManageTab.APPS) }
    val pagerState = rememberPagerState(initialPage = tab.ordinal, pageCount = { ManageTab.entries.size })
    var open by rememberSaveable(stateSaver = UserPackageSaver) { mutableStateOf<UserPackage?>(null) }
    var openOp by rememberSaveable { mutableStateOf<String?>(null) }
    var opQuery by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(pagerState.currentPage) {
        val next = ManageTab.entries[pagerState.currentPage]
        if (tab != next) {
            state.searchOpen = false
            tab = next
        }
    }

    LaunchedEffect(state.version) { state.load() }
    LaunchedEffect(state.apps, state.version) { state.loadLauncherless() }
    PackageChangesEffect { state.version++ }

    val rowUsers = remember(state.apps) { state.apps.mapTo(HashSet()) { it.app.user } }
    val filter =
        rememberListFilter(
            "APP_OPS",
            listOf(
                rememberUserField(rowUsers) { copy: AppCopy -> copy.app.user },
                kindField(state.launcherless).on(AppCopy::info),
            ),
            defaults = KIND_DEFAULT + ownUserDefault(),
        )

    val shown =
        remember(state.apps, state.query, sort.order, filter.value, state.launcherless, state.pinned) {
            state.apps.filteredAndSorted(filter, state.query, sort, pm).pinnedFirst(state.pinned)
        }

    val opened = open
    if (opened != null) {
        BackHandler { open = null }
        AppDetailScreen(
            app = opened,
            bottomPadding = bottomPadding,
            onBack = { open = null },
            onChanged = { state.version++ },
        )
        return
    }

    val openedOp = openOp?.let { name -> APP_OPS.firstOrNull { it.name == name } }
    if (openedOp != null) {
        BackHandler { openOp = null }
        OpAppsScreen(
            choice = openedOp,
            state = state,
            sort = sort,
            bottomPadding = bottomPadding,
            onBack = { openOp = null },
        )
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (state.selection.active && tab == ManageTab.APPS) {
            ManageSelectionBar(state, shown.map { it.app })
        } else {
            ManageTopBar(state, sort, filter, tab, onOpQueryChange = { opQuery = it }, onBack = onBack)
        }

        if (!state.selection.active) {
            PrimaryTabRow(selectedTabIndex = tab.ordinal) {
                Tab(
                    selected = tab == ManageTab.APPS,
                    onClick = { scope.launch { pagerState.animateScrollToPage(ManageTab.APPS.ordinal) } },
                    text = { Text(stringResource(R.string.manage_tab_per_app)) },
                )
                Tab(
                    selected = tab == ManageTab.OPS,
                    onClick = { scope.launch { pagerState.animateScrollToPage(ManageTab.OPS.ordinal) } },
                    text = { Text(stringResource(R.string.manage_tab_per_permission)) },
                )
            }
        }

        HorizontalPager(
            state = pagerState,
            userScrollEnabled = !state.selection.active,
            modifier = Modifier.fillMaxWidth().weight(1f),
        ) { page ->
            if (ManageTab.entries[page] == ManageTab.OPS) {
                OpsList(
                    query = opQuery,
                    onQueryChange = { opQuery = it },
                    searchOpen = state.searchOpen,
                    bottomPadding = bottomPadding,
                    onOpen = { openOp = it.name },
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    FilterPills(filter)
                    ListSearch(
                        query = state.query,
                        onQueryChange = { state.query = it },
                        hint = stringResource(R.string.search_apps),
                        watchOpen = state.searchOpen,
                    )

                    Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        val listState = rememberLazyListState()
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding =
                                PaddingValues(
                                    start = 16.dp,
                                    top = 4.dp,
                                    end = 16.dp,
                                    bottom = bottomPadding,
                                ),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(shown, key = { it.app.rowKey() }) { copy ->
                                ManageRow(state, copy, onOpen = { open = copy.app })
                            }
                        }

                        if (shown.isEmpty()) {
                            if (state.loading) {
                                LoadingMessage()
                            } else {
                                EmptyMessage(stringResource(emptyManageRes(state.query, filter.value)))
                            }
                        }

                        ScrollToTopButton(
                            listState = listState,
                            bottomPadding = bottomPadding,
                            modifier = Modifier.align(Alignment.BottomEnd),
                        )
                    }
                }
            }
        }
    }

    FilterSheet(filter, state.apps)

    if (state.bulkPicker) {
        BulkOpDialog(
            count = state.selection.targets(shown.map { it.app }, state.pinned).size,
            onDismiss = { state.bulkPicker = false },
            onApply = { choice, mode -> state.beginBulk(choice, mode, shown) { appLabel(pm, it.info) } },
        )
    }

    when (val bulk = state.bulkState) {
        is Confirm ->
            BulkConfirmDialog(
                request = bulk.request,
                onDismiss = { state.bulkState = null },
                onConfirm = { state.applyBulk(bulk.request) },
            )

        is Running -> BulkProgressDialog(bulk)
        is Finished ->
            BulkResultDialog(
                report = bulk.report,
                onDismiss = { state.bulkState = null },
            )

        null -> Unit
    }
}

@Composable
private fun ManageTopBar(
    state: ManageState,
    sort: AppSortState,
    filter: ListFilterState<AppCopy>,
    tab: ManageTab,
    onOpQueryChange: (String) -> Unit,
    onBack: (() -> Unit)?,
) {
    val onApps = tab == ManageTab.APPS
    ScreenTopBar(
        BarTitle.Text(stringResource(R.string.app_ops)),
        navigation = onBack?.let { BarNavigation.Back(it) },
        watchSearch =
            BarSearchToggle(
                open = state.searchOpen,
                onOpenChange = {
                    state.searchOpen = it
                    if (!it) {
                        if (onApps) state.query = "" else onOpQueryChange("")
                    }
                },
                contentDescription = stringResource(if (onApps) R.string.search_apps else R.string.search_ops),
            ),
        filter = if (onApps) ({ FilterButton(filter) }) else null,
        display = if (onApps) ({ AppDisplayButton(sort) }) else null,
    )
}

private fun List<AppCopy>.filteredAndSorted(
    filter: ListFilterState<AppCopy>,
    query: String,
    sort: AppSortState,
    pm: PackageManager,
): List<AppCopy> {
    val byFilter = filter(filter::matches)
    val trimmed = query.trim()
    val filtered =
        if (trimmed.isBlank()) {
            byFilter
        } else {
            byFilter.filter {
                appLabel(pm, it.info).contains(trimmed, ignoreCase = true) ||
                    it.app.packageName.contains(trimmed, ignoreCase = true)
            }
        }
    return filtered.sortedForDisplay(sort.order, AppCopy::info) { appLabel(pm, it.info) }
}

private fun List<AppCopy>.pinnedFirst(pinned: Set<UserPackage>): List<AppCopy> = sortedBy { it.app !in pinned }

private fun opIcon(name: String): ImageVector =
    when (name) {
        "RUN_IN_BACKGROUND" -> Icons.Outlined.History
        "RUN_ANY_IN_BACKGROUND" -> Icons.Outlined.PowerSettingsNew
        "START_FOREGROUND" -> Icons.Outlined.PlayArrow
        "WAKE_LOCK" -> Icons.Outlined.Coffee
        "POST_NOTIFICATION" -> Icons.Rounded.Notifications
        "READ_CLIPBOARD" -> Icons.Outlined.ContentPaste
        "SYSTEM_ALERT_WINDOW" -> Icons.Outlined.Layers
        "REQUEST_INSTALL_PACKAGES" -> Icons.Outlined.SystemUpdate
        "TOAST_WINDOW" -> Icons.Outlined.Info
        "PROJECT_MEDIA" -> Icons.Outlined.Devices
        "RECORD_AUDIO" -> Icons.Outlined.MusicNote
        "CAMERA" -> Icons.Outlined.Visibility
        "VIBRATE" -> Icons.Outlined.PhoneAndroid
        "MOCK_LOCATION" -> Icons.Outlined.WifiTethering
        "PICTURE_IN_PICTURE" -> Icons.Outlined.AspectRatio
        else -> Icons.Outlined.Layers
    }

@Composable
private fun OpsList(
    query: String,
    onQueryChange: (String) -> Unit,
    searchOpen: Boolean,
    bottomPadding: Dp,
    onOpen: (AppOpChoice) -> Unit,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val trimmed = query.trim()
    val shown =
        remember(trimmed, resources) {
            if (trimmed.isBlank()) {
                APP_OPS
            } else {
                APP_OPS.filter { choice ->
                    resources.getString(choice.label).contains(trimmed, ignoreCase = true) ||
                        resources.getString(choice.note).contains(trimmed, ignoreCase = true) ||
                        choice.name.contains(trimmed, ignoreCase = true)
                }
            }
        }

    Column(modifier = modifier) {
        ListSearch(
            query = query,
            onQueryChange = onQueryChange,
            hint = stringResource(R.string.search_ops),
            watchOpen = searchOpen,
        )

        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            val listState = rememberLazyListState()
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, top = 4.dp, end = 16.dp, bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(shown, key = { it.name }) { choice ->
                    SelectionCard(selected = false) {
                        SegmentedListItem(
                            onClick = { onOpen(choice) },
                            leadingContent = {
                                Icon(
                                    imageVector = opIcon(choice.name),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            headlineContent = { Text(stringResource(choice.label)) },
                            supportingContent = {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = stringResource(choice.note),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = choice.name,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            },
                            trailingContent = {
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            centerSlots = true,
                        )
                    }
                }
            }

            if (shown.isEmpty()) {
                EmptyMessage(stringResource(R.string.app_ops_empty))
            }

            ScrollToTopButton(
                listState = listState,
                bottomPadding = bottomPadding,
                modifier = Modifier.align(Alignment.BottomEnd),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OpAppsScreen(
    choice: AppOpChoice,
    state: ManageState,
    sort: AppSortState,
    bottomPadding: Dp,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val pm = context.packageManager
    val scope = rememberCoroutineScope()
    val ops = remember(choice.name) { OpAppsState(context, scope, choice.name) }

    LaunchedEffect(choice.name, state.apps, state.version) { ops.load(state.apps) }

    val rowUsers = remember(state.apps) { state.apps.mapTo(HashSet()) { it.app.user } }
    val filter =
        rememberListFilter(
            "APP_OP_${choice.name}",
            listOf(
                rememberUserField(rowUsers) { copy: AppCopy -> copy.app.user },
                kindField(state.launcherless).on(AppCopy::info),
            ),
            defaults = KIND_DEFAULT + ownUserDefault(),
        )

    val shown =
        remember(state.apps, ops.query, sort.order, filter.value, state.launcherless, state.pinned, ops.loadedModes) {
            state.apps
                .filteredAndSorted(filter, ops.query, sort, pm)
                .sortedBy { (ops.loadedModes[it.app] ?: OpMode.DEFAULT) == OpMode.DEFAULT }
                .pinnedFirst(state.pinned)
        }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenTopBar(
            BarTitle.Text(stringResource(choice.label), choice.name),
            navigation = BarNavigation.Back(onBack),
            watchSearch =
                BarSearchToggle(
                    open = ops.searchOpen,
                    onOpenChange = {
                        ops.searchOpen = it
                        if (!it) ops.query = ""
                    },
                    contentDescription = stringResource(R.string.search_apps),
                ),
            filter = { FilterButton(filter) },
            display = { AppDisplayButton(sort) },
        )

        FilterPills(filter)
        ListSearch(
            query = ops.query,
            onQueryChange = { ops.query = it },
            hint = stringResource(R.string.search_apps),
            watchOpen = ops.searchOpen,
        )

        if (!ops.running) {
            Text(
                text = stringResource(R.string.app_ops_needs_shizuku),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            val listState = rememberLazyListState()
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, top = 4.dp, end = 16.dp, bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(shown, key = { it.app.rowKey() }) { copy -> OpAppRow(state, ops, copy) }
            }

            if (shown.isEmpty()) {
                if (ops.loading) {
                    LoadingMessage()
                } else {
                    EmptyMessage(stringResource(emptyManageRes(ops.query, filter.value)))
                }
            }

            ScrollToTopButton(
                listState = listState,
                bottomPadding = bottomPadding,
                modifier = Modifier.align(Alignment.BottomEnd),
            )
        }
    }

    FilterSheet(filter, state.apps)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OpAppRow(state: ManageState, ops: OpAppsState, copy: AppCopy) {
    val pm = LocalContext.current.packageManager
    val (app, pi) = copy
    val removed = pi.applicationInfo == null
    SelectionCard(selected = false) {
        SegmentedListItem(
            focusableOnTelevision = false,
            leadingContent = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PinAppButton(app in state.pinned, onClick = { state.togglePin(app) })
                    if (removed) Box(modifier = Modifier.padding(20.dp)) else AppIcon(pi)
                }
            },
            headlineContent = { Text(appLabel(pm, pi)) },
            supportingContent = {
                Column {
                    AppRowLine(app.packageName) {
                        AppStatusChips(pi, hidden = pi.packageName in state.launcherless, removed = removed)
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 4.dp),
                    ) {
                        OpMode.entries.forEach { mode ->
                            FilterChip(
                                selected = ops.modeOf(app) == mode,
                                enabled = ops.running,
                                onClick = { ops.setMode(app, mode) },
                                label = { Text(opModeLabel(mode)) },
                            )
                        }
                    }
                }
            },
            centerSlots = true,
        )
    }
}

@Composable
private fun ManageSelectionBar(state: ManageState, shown: List<UserPackage>) {
    val count = state.selection.targets(shown, state.pinned).size
    SelectionTopBar(state.selection, shown) {
        SelectionActions(
            count,
            SelectionAction(stringResource(R.string.set_app_op), enabled = count > 0) { state.bulkPicker = true },
        )
    }
}

@Composable
private fun ManageRow(state: ManageState, copy: AppCopy, onOpen: () -> Unit) {
    val pm = LocalContext.current.packageManager
    val (app, pi) = copy
    val removed = pi.applicationInfo == null
    val isPinned = app in state.pinned
    val selected = state.selection.isSelected(app)
    SelectionCard(selected) {
        SegmentedListItem(
            modifier = Modifier.selectionClicks(state.selection, app, onOpen),
            focusableOnTelevision = false,
            leadingContent = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PinAppButton(isPinned, onClick = { state.togglePin(app) })
                    // No icon to load; the space keeps the labels aligned.
                    if (removed) Box(modifier = Modifier.padding(20.dp)) else AppIcon(pi)
                }
            },
            headlineContent = { Text(appLabel(pm, pi)) },
            supportingContent = {
                AppRowLine(app.packageName) {
                    AppStatusChips(
                        pi,
                        hidden = pi.packageName in state.launcherless,
                        removed = removed,
                    )
                    if (!state.selection.active) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            trailingContent =
                if (state.selection.active) {
                    { Checkbox(checked = selected, onCheckedChange = null) }
                } else {
                    null
                },
            centerSlots = true,
        )
    }
}

@StringRes
private fun emptyManageRes(query: String, filter: ListFilter): Int =
    when {
        query.isNotBlank() -> R.string.apps_no_match
        filter.clauses.isNotEmpty() -> R.string.manage_filter_empty
        else -> R.string.manage_empty
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BulkOpDialog(
    count: Int,
    onDismiss: () -> Unit,
    onApply: (AppOpChoice, OpMode) -> Unit,
) {
    var selectedOp by remember { mutableStateOf<AppOpChoice?>(null) }
    var selectedMode by remember { mutableStateOf<OpMode?>(null) }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.set_app_op)) },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.batch_selected_count, count),
                    style = MaterialTheme.typography.labelLarge,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.manage_bulk_note),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    text = stringResource(R.string.manage_bulk_pinned_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(12.dp))
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp)) {
                    items(APP_OPS, key = { it.name }) { choice ->
                        ChoiceRow(
                            selected = selectedOp?.name == choice.name,
                            label = stringResource(choice.label),
                            supporting = stringResource(choice.note),
                            onClick = { selectedOp = choice },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.manage_bulk_mode),
                    style = MaterialTheme.typography.labelLarge,
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OpMode.entries.forEach { mode ->
                        FilterChip(
                            selected = selectedMode == mode,
                            onClick = { selectedMode = mode },
                            label = { Text(opModeLabel(mode)) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            PillButton(
                onClick = {
                    val choice = selectedOp
                    val mode = selectedMode
                    if (choice != null && mode != null) onApply(choice, mode)
                },
                enabled = selectedOp != null && selectedMode != null,
            ) {
                Text(stringResource(R.string.manage_bulk_review))
            }
        },
        dismissButton = {
            PillButtonQuiet(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        },
    )
}

@Composable
private fun BulkConfirmDialog(
    request: BulkRequest,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    ConfirmDialog(
        title = stringResource(R.string.manage_bulk_confirm_title),
        onDismiss = onDismiss,
        onConfirm = onConfirm,
        confirmLabel = stringResource(R.string.apply),
    ) {
        Column {
            Text(
                text =
                    stringResource(
                        R.string.manage_bulk_confirm_op,
                        stringResource(request.choice.label),
                    )
            )
            Text(
                text =
                    stringResource(
                        R.string.manage_bulk_confirm_mode,
                        opModeLabel(request.mode),
                    )
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text =
                    stringResource(
                        R.string.manage_bulk_confirm_targets,
                        request.targets.size,
                    ),
                style = MaterialTheme.typography.titleSmall,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.manage_bulk_confirm_warning),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp)) {
                items(request.targets, key = { it.app.rowKey() }) { target ->
                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        Text(
                            text = target.label,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = target.app.line(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BulkProgressDialog(state: BulkState.Running) {
    val total = state.request.targets.size
    ProgressDialog(
        title = stringResource(R.string.manage_bulk_progress_title),
        fraction = if (total == 0) 0f else state.completed.toFloat() / total,
        caption = stringResource(R.string.labs_bulk_progress, state.completed, total),
    ) {
        Text(
            text =
                stringResource(
                    R.string.manage_bulk_confirm_op,
                    stringResource(state.request.choice.label),
                ),
            style = MaterialTheme.typography.bodySmall,
        )
        Text(
            text =
                stringResource(
                    R.string.manage_bulk_confirm_mode,
                    opModeLabel(state.request.mode),
                ),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun BulkResultDialog(report: BulkReport, onDismiss: () -> Unit) {
    val changed = report.outcomes.count { it.changed }
    val failed = report.outcomes.size - changed
    var failuresOnly by remember(report) { mutableStateOf(false) }

    DoneDialog(title = stringResource(R.string.manage_bulk_result_title), onDismiss = onDismiss) {
        Text(
            text = stringResource(R.string.labs_bulk_result_summary, changed, failed),
            style = MaterialTheme.typography.titleSmall,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text =
                stringResource(
                    R.string.manage_bulk_confirm_op,
                    stringResource(report.choice.label),
                ),
            style = MaterialTheme.typography.bodySmall,
        )
        Text(
            text =
                stringResource(
                    R.string.manage_bulk_confirm_mode,
                    opModeLabel(report.mode),
                ),
            style = MaterialTheme.typography.bodySmall,
        )
        if (failed > 0) {
            Spacer(modifier = Modifier.height(8.dp))
            FilterChip(
                selected = failuresOnly,
                onClick = { failuresOnly = !failuresOnly },
                label = { Text(stringResource(R.string.manage_bulk_failures_only)) },
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp)) {
            val shown =
                if (failuresOnly) {
                    report.outcomes.filterNot { it.changed }
                } else {
                    report.outcomes
                }
            items(shown, key = { it.app.rowKey() }) { outcome ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = outcome.label,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = outcome.app.line(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text =
                            stringResource(
                                if (outcome.changed) {
                                    R.string.manage_bulk_result_changed
                                } else {
                                    R.string.manage_bulk_result_failed
                                }
                            ),
                        style = MaterialTheme.typography.labelLarge,
                        color =
                            if (outcome.changed) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.error
                            },
                    )
                }
            }
        }
        if (failed > 0) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.manage_bulk_result_failed_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun opModeLabel(mode: OpMode): String =
    stringResource(
        when (mode) {
            DEFAULT -> R.string.default_label
            ALLOW -> R.string.allow
            IGNORE -> R.string.app_op_mode_ignore
            DENY -> R.string.deny
        }
    )

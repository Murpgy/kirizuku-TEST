package moe.shizuku.manager.ui.screen

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import moe.shizuku.manager.R
import moe.shizuku.manager.toolbox.ToolboxSlice
import moe.shizuku.manager.toolbox.ToolboxSlices
import moe.shizuku.manager.ui.Destination
import moe.shizuku.manager.ui.component.BarTitle
import moe.shizuku.manager.ui.component.FeaturePlateIcon
import moe.shizuku.manager.ui.component.ScreenTopBar
import moe.shizuku.manager.ui.component.ScrollingList
import moe.shizuku.manager.ui.component.SegmentedCard
import moe.shizuku.manager.ui.component.SegmentedListItem
import moe.shizuku.manager.ui.televisionReturnFocus

private val ActiveDotSize = 10.dp

/** Not a theme role: the palette follows the wallpaper, and this dot must mean the same on every device. */
private val ActiveGreen = Color(0xFF34C759)

/** The screens that are gone to rather than lived in, as one list instead of a tab each: the built Toolbox slices. */
@Composable
fun ToolboxScreen(bottomPadding: Dp, active: Boolean = true, onOpenTool: (ToolboxSlice) -> Unit) {
    val context = LocalContext.current

    // Re-read on every return to the tab, which is when a change made in a list is about to be looked at.
    var refresh by remember { mutableIntStateOf(0) }
    var activeSlices by remember { mutableStateOf<Set<ToolboxSlice>>(emptySet()) }
    var supported by remember { mutableStateOf(ToolboxSlices.ALL.filter { it.isSupported() }) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (active) refresh++
    }
    LaunchedEffect(active, refresh) {
        if (!active) return@LaunchedEffect
        supported = withContext(Dispatchers.IO) { ToolboxSlices.ALL.filter { it.askSupported() } }
        activeSlices = withContext(Dispatchers.IO) { activeSlices(context) }
    }

    // By translated name, so a new row lands where its name goes.
    val rows =
        supported.map { slice -> slice to stringResource(slice.title) }.sortedBy { (_, label) -> label.lowercase() }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenTopBar(BarTitle.Text(stringResource(R.string.tab_toolbox)))

        ScrollingList(
            bottomPadding = bottomPadding,
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding =
                PaddingValues(
                    start = 16.dp,
                    top = 16.dp,
                    end = 16.dp,
                    bottom = bottomPadding,
                ),
            spacing = 13.dp,
        ) {
            items(rows, key = { (slice, _) -> slice.route }) { (slice, label) ->
                SegmentedCard {
                    SegmentedListItem(
                        modifier = Modifier.televisionReturnFocus(Destination.Tool(slice)),
                        centerSlots = true,
                        leadingContent = {
                            Box {
                                FeaturePlateIcon(slice.icon)

                                if (slice in activeSlices) {
                                    Box(
                                        modifier =
                                            Modifier.align(Alignment.BottomEnd)
                                                .offset(x = 2.dp, y = 2.dp)
                                                .size(ActiveDotSize)
                                                .background(ActiveGreen, CircleShape)
                                    )
                                }
                            }
                        },
                        headlineContent = { Text(label) },
                        trailingContent = {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                            )
                        },
                        onClick = { onOpenTool(slice) },
                    )
                }
            }
        }
    }
}

/**
 * The slices doing something now: switched on *and* with apps to act on, since either alone is a setting, not a state.
 * Some ask the platform, so this runs off the main thread. Browsers like app ops have no state to report.
 */
private fun activeSlices(context: Context): Set<ToolboxSlice> =
    ToolboxSlices.ALL.filterTo(mutableSetOf()) { it.isActive(context) }

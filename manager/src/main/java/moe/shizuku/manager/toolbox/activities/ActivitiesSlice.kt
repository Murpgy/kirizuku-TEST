package moe.shizuku.manager.toolbox.activities

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import kotlin.concurrent.thread
import moe.shizuku.manager.R
import moe.shizuku.manager.log.WatchCause
import moe.shizuku.manager.manage.Activities
import moe.shizuku.manager.toolbox.ToolboxSlice
import moe.shizuku.manager.ui.screen.ActivitiesScreen

object ActivitiesSlice : ToolboxSlice {
    override val route = "activities"
    override val title = R.string.tab_activities
    override val icon = Icons.Outlined.Widgets

    /**
     * An activity launched through the assistant is swapped out and swapped back within a couple of seconds, and the
     * only way that goes wrong for good is the process dying in between. The backup is on disk for exactly that, and
     * this is the only thing that reads it: leaving somebody without an assistant is far worse than not launching the
     * activity.
     */
    override fun start(context: Context, cause: WatchCause) {
        if (cause == PROCESS_START) {
            val _ = thread(name = "activities-assistant-restore") { Activities.restorePending() }
        }
    }

    @Composable
    override fun Screen(onBack: () -> Unit) {
        ActivitiesScreen(bottomPadding = 0.dp, onBack = onBack)
    }
}

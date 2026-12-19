package moe.shizuku.manager.toolbox.forcedark

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import moe.shizuku.manager.R
import moe.shizuku.manager.log.HidingWhat
import moe.shizuku.manager.manage.ForceDark
import moe.shizuku.manager.manage.ForceDarkHold
import moe.shizuku.manager.toolbox.ForegroundHold
import moe.shizuku.manager.toolbox.SliceBackup
import moe.shizuku.manager.toolbox.ToolboxSlice
import moe.shizuku.manager.toolbox.WatchNotice
import moe.shizuku.manager.ui.screen.ForceDarkScreen

object ForceDarkSlice : ToolboxSlice {
    override val route = "forcedark"
    override val title = R.string.tab_force_dark
    override val icon = Icons.Outlined.DarkMode

    override fun isActive(context: Context) = ForceDark.hasWorkToDo()

    override val switch = ForceDarkSwitch

    // Whether the switches are held now, and the theme an earlier version held: facts about this install.
    override val backup = SliceBackup(excludedKeys = setOf("force_dark_applied", "force_dark_saved_night_mode"))

    override val foregroundHold =
        object : ForegroundHold {
            override fun hasWork() = ForceDark.hasWorkToDo()

            override fun applyFor(foreground: String?) = ForceDarkHold.applyFor(foreground)

            override fun restore() = ForceDarkHold.restore()

            override val passFailed = HidingWhat.FORCE_DARK_PASS_FAILED

            override fun notice() =
                WatchNotice(
                    R.string.force_dark_notification_title,
                    if (ForceDarkHold.isApplied()) {
                        R.string.force_dark_notification_text
                    } else {
                        R.string.force_dark_notification_watching
                    },
                )
        }

    @Composable
    override fun Screen(onBack: () -> Unit) {
        ForceDarkScreen(bottomPadding = 0.dp, onBack = onBack)
    }
}

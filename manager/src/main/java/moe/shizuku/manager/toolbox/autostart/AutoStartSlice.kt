package moe.shizuku.manager.toolbox.autostart

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import moe.shizuku.manager.R
import moe.shizuku.manager.manage.AppOps
import moe.shizuku.manager.manage.gate.AutoStartGate
import moe.shizuku.manager.toolbox.BackupApps
import moe.shizuku.manager.toolbox.SliceBackup
import moe.shizuku.manager.toolbox.ToolboxSlice
import moe.shizuku.manager.ui.screen.AppToggleScreen
import moe.shizuku.manager.ui.screen.BlockList
import moe.shizuku.manager.users.UserPackage

object AutoStartSlice : ToolboxSlice {
    override val route = "autostart"
    override val title = R.string.tab_autostart
    override val icon = Icons.Outlined.RestartAlt

    override fun isActive(context: Context) = AppOps.readOpDeniedInstalled(AutoStartGate.OP).isNotEmpty()

    override val switch = AutoStartSwitch

    // The platform is the record: the denied apps, not the gate's copy of them.
    override val backup =
        SliceBackup(
            apps =
                object : BackupApps {
                    override val key = "autostart"

                    override fun read() = AppOps.readOpDeniedInstalled(AutoStartGate.OP)

                    override fun write(app: UserPackage, on: Boolean) {
                        val _ = AppOps.setOpBlocked(app, AutoStartGate.OP, on)
                    }
                }
        )

    @Composable
    override fun Screen(onBack: () -> Unit) {
        AppToggleScreen(feature = AutoStartBlockList, bottomPadding = 0.dp, onBack = onBack)
    }
}

/** An app op the platform lists in one command. */
object AutoStartBlockList : BlockList {
    override val name = "AUTOSTART"
    override val titleRes = R.string.tab_autostart
    override val icon = Icons.Outlined.RestartAlt
    override val needsShellToBlock = true

    override fun readBlocked() = AppOps.readOpDeniedInstalled(AutoStartGate.OP)

    override fun setBlocked(context: Context, app: UserPackage, block: Boolean) =
        AppOps.setOpBlocked(app, AutoStartGate.OP, block)

    override fun setGate(context: Context, on: Boolean) = AutoStartGate.setOn(on)
}

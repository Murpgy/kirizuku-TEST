package moe.shizuku.manager.toolbox.accessibility

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import moe.shizuku.manager.R
import moe.shizuku.manager.accessibility.AccessibilityKeepAlive
import moe.shizuku.manager.accessibility.AccessibilityKeepAliveService
import moe.shizuku.manager.toolbox.BackupFile
import moe.shizuku.manager.toolbox.SliceBackup
import moe.shizuku.manager.toolbox.ToolboxSlice
import moe.shizuku.manager.toolbox.WhenAbsent
import moe.shizuku.manager.ui.screen.AccessibilityScreen

object AccessibilitySlice : ToolboxSlice {
    override val route = "accessibility"
    override val title = R.string.tab_accessibility
    override val icon = Icons.Outlined.AccessibilityNew

    override fun isActive(context: Context) =
        AccessibilityKeepAlive.isEnabled(context) && AccessibilityKeepAlive.pinned(context).isNotEmpty()

    override val backup =
        SliceBackup(
            files = listOf(BackupFile("accessibility", AccessibilityKeepAlive.FILE, WhenAbsent.CLEAR)),
            afterRestore = AccessibilityKeepAliveService::refresh,
        )

    @Composable
    override fun Screen(onBack: () -> Unit) {
        AccessibilityScreen(bottomPadding = 0.dp, onBack = onBack)
    }
}

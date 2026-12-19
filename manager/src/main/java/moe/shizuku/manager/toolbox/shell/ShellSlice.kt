package moe.shizuku.manager.toolbox.shell

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import moe.shizuku.manager.R
import moe.shizuku.manager.shell.ShellBookmarks
import moe.shizuku.manager.toolbox.BackupFile
import moe.shizuku.manager.toolbox.SliceBackup
import moe.shizuku.manager.toolbox.ToolboxSlice
import moe.shizuku.manager.toolbox.WhenAbsent
import moe.shizuku.manager.ui.screen.ShellScreen

object ShellSlice : ToolboxSlice {
    override val route = "shell"
    override val title = R.string.shell
    override val icon = Icons.Outlined.Terminal

    // The bookmarks, not the history. A backup made before bookmarks were kept leaves them alone.
    override val backup = SliceBackup(files = listOf(BackupFile("bookmarks", ShellBookmarks.PREFS, WhenAbsent.KEEP)))

    @Composable
    override fun Screen(onBack: () -> Unit) {
        ShellScreen(bottomPadding = 0.dp, onBack = onBack)
    }
}

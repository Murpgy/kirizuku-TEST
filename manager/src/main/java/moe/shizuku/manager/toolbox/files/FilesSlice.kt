package moe.shizuku.manager.toolbox.files

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import moe.shizuku.manager.R
import moe.shizuku.manager.toolbox.ToolboxSlice
import moe.shizuku.manager.ui.screen.FilesScreen

object FilesSlice : ToolboxSlice {
    override val route = "files"
    override val title = R.string.tab_files
    override val icon = Icons.Outlined.FolderOpen

    @Composable
    override fun Screen(onBack: () -> Unit) {
        FilesScreen(bottomPadding = 0.dp, onBack = onBack)
    }
}

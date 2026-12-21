package moe.shizuku.manager.toolbox.mergesplits

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import moe.shizuku.manager.R
import moe.shizuku.manager.toolbox.ToolboxSlice

object MergeSplitsSlice : ToolboxSlice {
    override val route = "mergesplits"
    override val title = R.string.tab_merge_splits
    override val icon = Icons.Outlined.FolderZip

    @Composable
    override fun Screen(onBack: () -> Unit) {
        MergeSplitsScreen(bottomPadding = 0.dp, onBack = onBack)
    }
}

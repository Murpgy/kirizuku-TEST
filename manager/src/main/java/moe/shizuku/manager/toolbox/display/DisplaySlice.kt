package moe.shizuku.manager.toolbox.display

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import moe.shizuku.manager.R
import moe.shizuku.manager.toolbox.ToolboxSlice
import moe.shizuku.manager.ui.screen.DisplayScreen

object DisplaySlice : ToolboxSlice {
    override val route = "display"
    override val title = R.string.tab_display
    override val icon = Icons.Outlined.AspectRatio

    @Composable
    override fun Screen(onBack: () -> Unit) {
        DisplayScreen(bottomPadding = 0.dp, onBack = onBack)
    }
}

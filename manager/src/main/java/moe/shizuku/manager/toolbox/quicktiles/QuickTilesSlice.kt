package moe.shizuku.manager.toolbox.quicktiles

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import moe.shizuku.manager.R
import moe.shizuku.manager.toolbox.ToolboxSlice
import moe.shizuku.manager.ui.screen.QuickTilesScreen

object QuickTilesSlice : ToolboxSlice {
    override val route = "quicktiles"
    override val title = R.string.labs_quick_tiles
    override val icon = Icons.Outlined.Tune

    @Composable
    override fun Screen(onBack: () -> Unit) {
        QuickTilesScreen(bottomPadding = 0.dp, onBack = onBack)
    }
}

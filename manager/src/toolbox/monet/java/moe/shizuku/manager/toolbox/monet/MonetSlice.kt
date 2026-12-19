package moe.shizuku.manager.toolbox.monet

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.runtime.Composable
import moe.shizuku.manager.R
import moe.shizuku.manager.toolbox.ToolboxSlice

object MonetSlice : ToolboxSlice {
    override val route = "monet"
    override val title = R.string.monet_title
    override val icon = Icons.Outlined.Palette

    @Composable
    override fun Screen(onBack: () -> Unit) {
        MonetScreen(onBack = onBack)
    }
}

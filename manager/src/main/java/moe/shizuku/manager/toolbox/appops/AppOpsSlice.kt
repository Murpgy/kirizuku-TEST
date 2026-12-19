package moe.shizuku.manager.toolbox.appops

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import moe.shizuku.manager.R
import moe.shizuku.manager.toolbox.ToolboxSlice
import moe.shizuku.manager.ui.screen.ManageScreen

object AppOpsSlice : ToolboxSlice {
    override val route = "appops"
    override val title = R.string.app_ops
    override val icon = Icons.Outlined.AdminPanelSettings

    @Composable
    override fun Screen(onBack: () -> Unit) {
        ManageScreen(bottomPadding = 0.dp, onBack = onBack)
    }
}

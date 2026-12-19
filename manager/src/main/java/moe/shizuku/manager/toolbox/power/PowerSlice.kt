package moe.shizuku.manager.toolbox.power

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import moe.shizuku.manager.R
import moe.shizuku.manager.toolbox.ToolboxSlice
import moe.shizuku.manager.ui.screen.PowerScreen

object PowerSlice : ToolboxSlice {
    override val route = "power"
    override val title = R.string.tab_power
    override val icon = Icons.Outlined.PowerSettingsNew

    @Composable
    override fun Screen(onBack: () -> Unit) {
        PowerScreen(bottomPadding = 0.dp, onBack = onBack)
    }
}

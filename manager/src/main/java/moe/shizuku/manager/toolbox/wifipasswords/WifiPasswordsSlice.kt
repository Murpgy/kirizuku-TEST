package moe.shizuku.manager.toolbox.wifipasswords

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import moe.shizuku.manager.R
import moe.shizuku.manager.toolbox.ToolboxSlice
import moe.shizuku.manager.ui.screen.WifiPasswordsScreen

object WifiPasswordsSlice : ToolboxSlice {
    override val route = "wifipasswords"
    override val title = R.string.tab_wifi_passwords
    override val icon = Icons.Outlined.Wifi

    @Composable
    override fun Screen(onBack: () -> Unit) {
        WifiPasswordsScreen(bottomPadding = 0.dp, onBack = onBack)
    }
}

package moe.shizuku.manager.toolbox.deviceinfo

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import moe.shizuku.manager.R
import moe.shizuku.manager.toolbox.ToolboxSlice
import moe.shizuku.manager.ui.screen.DeviceInfoScreen

object DeviceInfoSlice : ToolboxSlice {
    override val route = "deviceinfo"
    override val title = R.string.tab_device_info
    override val icon = Icons.Outlined.PhoneAndroid

    @Composable
    override fun Screen(onBack: () -> Unit) {
        DeviceInfoScreen(bottomPadding = 0.dp, onBack = onBack)
    }
}

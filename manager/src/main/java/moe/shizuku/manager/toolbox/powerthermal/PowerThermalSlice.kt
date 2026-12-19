package moe.shizuku.manager.toolbox.powerthermal

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.runtime.Composable
import moe.shizuku.manager.R
import moe.shizuku.manager.toolbox.ToolboxSlice
import moe.shizuku.manager.toolbox.power.PowerThermalScreen

object PowerThermalSlice : ToolboxSlice {
    override val route = "powerthermal"
    override val title = R.string.power_thermal_title
    override val icon = Icons.Outlined.Bolt

    @Composable
    override fun Screen(onBack: () -> Unit) {
        PowerThermalScreen(onBack = onBack)
    }
}

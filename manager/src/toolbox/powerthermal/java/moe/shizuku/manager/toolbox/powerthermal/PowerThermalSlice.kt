package moe.shizuku.manager.toolbox.powerthermal

import androidx.compose.material.icons.vendoredIcon
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import moe.shizuku.manager.R
import moe.shizuku.manager.toolbox.ToolboxSlice

object PowerThermalSlice : ToolboxSlice {
    override val route = "powerthermal"
    override val title = R.string.power_thermal_title
    override val icon: ImageVector by lazy { vendoredIcon(R.drawable.ic_mi_outlined_speed, "ic_mi_outlined_speed") }

    @Composable
    override fun Screen(onBack: () -> Unit) {
        PowerThermalScreen(onBack = onBack)
    }
}

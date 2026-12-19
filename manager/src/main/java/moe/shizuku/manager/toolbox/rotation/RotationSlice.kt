package moe.shizuku.manager.toolbox.rotation

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import moe.shizuku.manager.R
import moe.shizuku.manager.manage.RotationOverride
import moe.shizuku.manager.toolbox.ToolboxSlice
import moe.shizuku.manager.ui.screen.RotationScreen

object RotationSlice : ToolboxSlice {
    override val route = "rotation"
    override val title = R.string.rotation
    override val icon = Icons.Outlined.ScreenRotation

    override fun isSupported() = RotationOverride.isSupported()

    override fun isActive(context: Context) = RotationOverride.isSupported() && RotationOverride.hasWorkToDo()

    @Composable
    override fun Screen(onBack: () -> Unit) {
        RotationScreen(bottomPadding = 0.dp, onBack = onBack)
    }
}

package moe.shizuku.manager.toolbox.install

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import moe.shizuku.manager.R
import moe.shizuku.manager.toolbox.ApkInstaller
import moe.shizuku.manager.toolbox.ToolboxSlice
import moe.shizuku.manager.ui.screen.InstallerScreen

object InstallSlice : ToolboxSlice {
    override val route = "install"
    override val title = R.string.tab_install
    override val icon = Icons.Outlined.Android

    override val apkInstaller =
        object : ApkInstaller {
            @Composable
            override fun Install(path: String, onBack: () -> Unit) {
                InstallerScreen(path = path, bottomPadding = 0.dp, onBack = onBack)
            }
        }

    @Composable
    override fun Screen(onBack: () -> Unit) {
        InstallerScreen(path = null, bottomPadding = 0.dp, onBack = onBack)
    }
}

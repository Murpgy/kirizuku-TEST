package moe.shizuku.manager.toolbox.log

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import moe.shizuku.manager.R
import moe.shizuku.manager.toolbox.ToolboxSlice
import moe.shizuku.manager.ui.screen.LogScreen

object LogSlice : ToolboxSlice {
    override val route = "log"
    override val title = R.string.tab_log
    override val icon = Icons.AutoMirrored.Outlined.ReceiptLong

    @Composable
    override fun Screen(onBack: () -> Unit) {
        LogScreen(bottomPadding = 0.dp, onBack = onBack)
    }
}

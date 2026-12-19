package moe.shizuku.manager.toolbox.forcedark

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import moe.shizuku.manager.R
import moe.shizuku.manager.manage.ForceDark
import moe.shizuku.manager.manage.LabSwitch
import moe.shizuku.manager.service.HidingWatchService

object ForceDarkSwitch : LabSwitch {
    override val name = "FORCE_DARK"
    override val label = R.string.tab_force_dark
    override val image = Icons.Outlined.DarkMode

    override fun isOn() = ForceDark.isEnabled()

    override fun apply(context: Context, on: Boolean): Boolean {
        ForceDark.setEnabled(on)
        HidingWatchService.refresh(context)
        return on
    }
}

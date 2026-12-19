package moe.shizuku.manager.toolbox.autostart

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.RestartAlt
import moe.shizuku.manager.R
import moe.shizuku.manager.manage.LabSwitch
import moe.shizuku.manager.manage.gate.AutoStartGate

object AutoStartSwitch : LabSwitch {
    override val name = "AUTOSTART"
    override val label = R.string.tab_autostart
    override val image = Icons.Outlined.RestartAlt

    override fun isOn() = AutoStartGate.isOn()

    override fun apply(context: Context, on: Boolean) = if (AutoStartGate.setOn(on)) on else isOn()
}

package moe.shizuku.manager.toolbox.firewall

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Shield
import moe.shizuku.manager.R
import moe.shizuku.manager.manage.FirewallChain
import moe.shizuku.manager.manage.LabSwitch

object FirewallSwitch : LabSwitch {
    override val name = "FIREWALL"
    override val label = R.string.firewall
    override val image = Icons.Outlined.Shield

    override fun isOn() = FirewallChain.isOn()

    override fun apply(context: Context, on: Boolean) = if (FirewallChain.setOn(on)) on else FirewallChain.isOn()
}

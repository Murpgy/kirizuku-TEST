package moe.shizuku.manager.toolbox.firewall

import android.content.Context
import android.os.Build
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import moe.shizuku.manager.R
import moe.shizuku.manager.manage.AppFirewall
import moe.shizuku.manager.manage.FirewallChain
import moe.shizuku.manager.manage.FirewallList
import moe.shizuku.manager.manage.gate.FirewallGate
import moe.shizuku.manager.toolbox.ToolboxSlice
import moe.shizuku.manager.ui.screen.AppToggleScreen
import moe.shizuku.manager.ui.screen.BlockList
import moe.shizuku.manager.ui.screen.MobileOnly
import moe.shizuku.manager.users.UserPackage

object FirewallSlice : ToolboxSlice {
    override val route = "firewall"
    override val title = R.string.firewall
    override val icon = Icons.Outlined.Shield

    // Android 13 has chain 3; on 11 and 12 some ROMs expose it and some do not, so the device is asked.
    override fun isSupported() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    override fun askSupported() = isSupported() || FirewallChain.isAvailable()

    override fun isActive(context: Context) = FirewallList.readFirewallBlockedInstalled().isNotEmpty()

    override val switch = FirewallSwitch

    @Composable
    override fun Screen(onBack: () -> Unit) {
        AppToggleScreen(feature = FirewallBlockList, bottomPadding = 0.dp, onBack = onBack)
    }
}

/** The firewall bit is per package and not an app op, so the list keeps its own record. */
object FirewallBlockList : BlockList {
    override val name = "FIREWALL"
    override val titleRes = R.string.firewall
    override val icon = Icons.Outlined.Shield
    override val needsShellToBlock = false

    override fun readBlocked() = FirewallList.readFirewallBlockedInstalled()

    override fun setBlocked(context: Context, app: UserPackage, block: Boolean) =
        AppFirewall.setNetworkBlocked(context, app, block)

    override fun setGate(context: Context, on: Boolean) = FirewallGate.setOn(context, on)

    override val mobileOnly =
        object : MobileOnly {
            override fun isSupported() = AppFirewall.supportsMobileOnly()

            override fun read() = FirewallList.readFirewallMobileOnly()

            override fun set(context: Context, app: UserPackage, on: Boolean) =
                AppFirewall.setFirewallMobileOnly(context, app, on)
        }
}

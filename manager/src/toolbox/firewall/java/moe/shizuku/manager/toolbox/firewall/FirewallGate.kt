package moe.shizuku.manager.toolbox.firewall

import android.content.Context
import moe.shizuku.manager.manage.AppFirewall
import moe.shizuku.manager.manage.FirewallList
import moe.shizuku.manager.manage.gate.BlockedGates

/**
 * The whole firewall list as one switch. The firewall has no rule of its own, so off records the list and unblocks it,
 * on re-blocks it: a round trip returns exactly what was there.
 */
object FirewallGate {

    private const val KEY = "FIREWALL"

    fun setOn(context: Context, on: Boolean): Boolean =
        BlockedGates.set(KEY, on, FirewallList::readFirewallBlockedInstalled) { app, block ->
            AppFirewall.setNetworkBlocked(context, app, block)
        }
}

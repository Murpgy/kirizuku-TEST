package moe.shizuku.manager.manage.gate

import moe.shizuku.manager.manage.AppOps

/**
 * The whole autostart list as one switch: on means its apps are denied the op, off means every one of them is allowed
 * again and the list is kept for when it goes back on. The screen, a tile and a widget all work this one switch.
 */
object AutoStartGate {

    /** The key the gate's own record is kept under, which is the feature's name. */
    private const val KEY = "AUTOSTART"

    /** The op behind autostart: the blunter half of RUN_IN_BACKGROUND. */
    const val OP = "RUN_ANY_IN_BACKGROUND"

    fun isOn(): Boolean = BlockedGates.isEnabled(KEY)

    fun setOn(on: Boolean): Boolean =
        BlockedGates.set(KEY, on, { AppOps.readOpDeniedInstalled(OP) }) { app, block ->
            AppOps.setOpBlocked(app, OP, block)
        }
}

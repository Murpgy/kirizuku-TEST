package moe.shizuku.manager.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import moe.shizuku.manager.service.AdbScreenWatchService

/**
 * Fired by the screen watch's elapsed-realtime alarm once a screen-off has lasted the full delay. The alarm is
 * scheduled by [AdbScreenWatchService] while the screen is on; this receiver only forwards to its disable path,
 * which re-checks that the screen really is still off before writing anything.
 */
class AdbScreenOffReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        AdbScreenWatchService.disableWirelessNow(context)
    }
}

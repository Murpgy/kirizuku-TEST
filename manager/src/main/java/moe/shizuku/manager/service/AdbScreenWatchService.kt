package moe.shizuku.manager.service

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import moe.shizuku.manager.MainActivity
import moe.shizuku.manager.R
import moe.shizuku.manager.ShizukuSettings
import moe.shizuku.manager.ktx.isUserUnlockedCompat
import moe.shizuku.manager.ktx.registerNotExportedReceiver
import moe.shizuku.manager.log.StartTrigger
import moe.shizuku.manager.receiver.AdbScreenOffReceiver
import moe.shizuku.manager.receiver.ShizukuReceiverStarter
import moe.shizuku.manager.start.writeGlobalSetting
import moe.shizuku.manager.utils.createChannelCompat
import moe.shizuku.manager.utils.notificationManager
import moe.shizuku.manager.utils.pendingActivity
import moe.shizuku.manager.utils.tryStartForegroundSpecialUse

/**
 * Holds wireless debugging off while the screen is off, and brings it back when the screen turns on.
 *
 * A wireless `adbd` is not free at idle: its listener and mDNS responder keep timers that expire during suspend
 * attempts (measured on a Poco F8 Pro in Dec 2026, they abort suspend as anonymous `[timerfd]` wakeup sources
 * hundreds of times an hour, each abort costing a full freeze/thaw wake episode in system_server). The screen is
 * the only moment that cost matters, so the watch turns wireless debugging off SCREEN_OFF_DELAY_MS after the
 * screen goes off — via an elapsed-realtime alarm, because a handler timer would only count awake time while the
 * device is suspended — and back on at the next screen-on, nudging the normal start path to restart the server.
 *
 * Everything here is manager-side: turning wireless debugging off stops `adbd` and the server with it, so the
 * watch has to live in a process that survives that, which is this app. The start funnel
 * ([ShizukuReceiverStarter]) additionally refuses unattended starts while the screen is off and this preference
 * is on, so the watchdog cannot immediately undo the watch.
 */
class AdbScreenWatchService : Service() {

    companion object {
        private const val CHANNEL_ID = "adb_screen_watch"
        private const val NOTIFICATION_ID = 1455
        private const val ADB_WIFI_KEY = "adb_wifi_enabled"

        /** Settle delay after the screen comes on, matching the accessibility keep-alive's. */
        private const val SCREEN_ON_DELAY_MS = 1_500L

        /** How long the screen stays off before wireless debugging is turned off. */
        private const val SCREEN_OFF_DELAY_MS = 600_000L

        /** Wireless debugging was turned off by this watch and not yet back on. */
        private val wirelessOffByUs = AtomicBoolean(false)

        /** Starts or stops the watch to match the preference. */
        fun refresh(context: Context) {
            val intent = Intent(context, AdbScreenWatchService::class.java)
            if (!ShizukuSettings.getAdbScreenOff()) {
                val _ = runCatching { context.stopService(intent) }
                return
            }
            val _ = runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        /** A process that died while the preference was on starts the watch again rather than leaving the toggle unmanaged. */
        fun startIfArmed(context: Context) {
            if (!context.isUserUnlockedCompat() || !ShizukuSettings.getAdbScreenOff()) return
            refresh(context.applicationContext)
        }

        /**
         * The screen-off alarm fired: turn wireless debugging off if the screen really is still off. Runs in the
         * manager process, so it works even if this service's own process was frozen between scheduling and firing.
         */
        fun disableWirelessNow(context: Context) {
            val app = context.applicationContext
            val powerManager = app.getSystemService(PowerManager::class.java) ?: return
            if (powerManager.isInteractive || !ShizukuSettings.getAdbScreenOff()) return
            thread(name = "adb-screen-off") {
                if (runCatching { app.writeGlobalSetting(ADB_WIFI_KEY, 0) }.getOrDefault(false)) {
                    wirelessOffByUs.set(true)
                }
            }
        }

        private fun disablePendingIntent(context: Context): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                0,
                Intent(context, AdbScreenOffReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val handler = Handler(Looper.getMainLooper())

    private val enableRunnable = Runnable { enableWireless() }

    private val screenReceiver =
        object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                when (intent.action) {
                    Intent.ACTION_SCREEN_OFF -> {
                        handler.removeCallbacks(enableRunnable)
                        val alarmManager = getSystemService(AlarmManager::class.java) ?: return
                        alarmManager.setAndAllowWhileIdle(
                            AlarmManager.ELAPSED_REALTIME_WAKEUP,
                            SystemClock.elapsedRealtime() + SCREEN_OFF_DELAY_MS,
                            disablePendingIntent(context),
                        )
                    }
                    Intent.ACTION_SCREEN_ON,
                    Intent.ACTION_USER_PRESENT -> {
                        getSystemService(AlarmManager::class.java)?.cancel(disablePendingIntent(context))
                        handler.removeCallbacks(enableRunnable)
                        handler.postDelayed(enableRunnable, SCREEN_ON_DELAY_MS)
                    }
                }
            }
        }

    override fun onCreate() {
        super.onCreate()
        notificationManager.createChannelCompat(
            CHANNEL_ID,
            getString(R.string.adb_screen_watch_channel),
            NotificationManager.IMPORTANCE_LOW,
            showBadge = false,
        )
        if (
            !tryStartForegroundSpecialUse(NOTIFICATION_ID, notification()) {
                // Nothing failed that a later start would not retry; give up rather than linger headless.
            }
        ) {
            stopSelf()
            return
        }
        registerNotExportedReceiver(
            screenReceiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
            },
        )
    }

    /** Sticky: the watch is the only thing that knows wireless debugging is being held off. */
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        getSystemService(AlarmManager::class.java)?.cancel(disablePendingIntent(this))
        val _ = runCatching { unregisterReceiver(screenReceiver) }
        scope.cancel()
        // Stopped by hand while wireless debugging was held off: put it back the way it was found.
        if (wirelessOffByUs.getAndSet(false)) {
            val app = applicationContext
            thread(name = "adb-screen-on") {
                val _ = runCatching { app.writeGlobalSetting(ADB_WIFI_KEY, 1) }
                val _ = runCatching { ShizukuReceiverStarter.start(app, trigger = StartTrigger.SWITCH) }
            }
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun enableWireless() {
        scope.launch {
            if (!ShizukuSettings.getAdbScreenOff()) return@launch
            val _ = runCatching { applicationContext.writeGlobalSetting(ADB_WIFI_KEY, 1) }
            wirelessOffByUs.set(false)
            // Wireless debugging just came up; the normal start decides whether the server needs (re)starting.
            val _ = runCatching { ShizukuReceiverStarter.start(applicationContext, trigger = StartTrigger.SWITCH) }
        }
    }

    private fun notification(): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_system_icon)
            .setContentIntent(pendingActivity(5, Intent(this, MainActivity::class.java)))
            .setContentTitle(getString(R.string.adb_screen_watch_title))
            .setContentText(getString(R.string.adb_screen_watch_text))
            .setOngoing(true)
            .build()
}

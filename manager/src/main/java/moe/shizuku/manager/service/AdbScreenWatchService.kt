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
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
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
import moe.shizuku.manager.log.Log
import moe.shizuku.manager.log.SettingsWrite
import moe.shizuku.manager.log.SettingsWriteWhat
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
 * watch has to live in a process that survives that, which is this app. Held-off state is persisted, so a process
 * death between screen-off and screen-on is reconciled on the next start instead of forgotten. The central
 * settings-write guard and the start funnel additionally refuse to bring wireless debugging back while the
 * screen is off, so the watchdog cannot immediately undo the watch.
 */
class AdbScreenWatchService : Service() {

    companion object {
        private const val CHANNEL_ID = "adb_screen_watch"
        private const val NOTIFICATION_ID = 1455
        private const val CONTENT_REQUEST_CODE = 5
        private const val STOP_REQUEST_CODE = 6
        private const val ADB_WIFI_KEY = "adb_wifi_enabled"

        const val ACTION_STOP = "moe.shizuku.manager.action.ADB_SCREEN_WATCH_STOP"

        /** Settle delay after the screen comes on, matching the accessibility keep-alive's. */
        private const val SCREEN_ON_DELAY_MS = 1_500L

        /** How long the screen stays off before wireless debugging is turned off. */
        private const val SCREEN_OFF_DELAY_MS = 600_000L

        /** Starts or stops the watch to match the preference. */
        fun refresh(context: Context) {
            val intent = Intent(context, AdbScreenWatchService::class.java)
            if (!ShizukuSettings.getAdbScreenOff()) {
                val _ = runCatching { context.stopService(intent) }
                return
            }
            val _ =
                runCatching { ContextCompat.startForegroundService(context, intent) }
                    .onFailure { Log.event(SettingsWrite(SettingsWriteWhat.FAILED, "adb_screen_watch")) }
        }

        /** A process that died while the preference was on starts the watch again rather than leaving the toggle unmanaged. */
        fun startIfArmed(context: Context) {
            if (!context.isUserUnlockedCompat() || !ShizukuSettings.getAdbScreenOff()) return
            refresh(context.applicationContext)
        }

        /**
         * Wireless debugging is being held off for a dark screen: the preference is on, the device is unlocked,
         * and the screen is off. The watchdog treats a held-off death as expected, and no settings write brings
         * wireless debugging back while this holds.
         */
        fun holding(context: Context): Boolean {
            if (!ShizukuSettings.getAdbScreenOff() || !context.isUserUnlockedCompat()) return false
            val powerManager = context.applicationContext.getSystemService(PowerManager::class.java) ?: return false
            return !powerManager.isInteractive
        }

        /**
         * The screen-off alarm fired: turn wireless debugging off if the screen really is still off. Blocking;
         * callers run it off the main thread. The stored screen-off moment is the generation check: a screen-on
         * since the alarm was scheduled clears it, and this then does nothing.
         */
        fun disableWirelessNow(context: Context) {
            val app = context.applicationContext
            if (!ShizukuSettings.getAdbScreenOff()) return
            val powerManager = app.getSystemService(PowerManager::class.java) ?: return
            if (powerManager.isInteractive || ShizukuSettings.getAdbScreenOffAt() <= 0L) return
            // The server's death from this is ours, not a crash: without the mark the watchdog would report it.
            WatchdogGuard.expectDeath()
            val written = runCatching { app.writeGlobalSetting(ADB_WIFI_KEY, 0) }.getOrDefault(false)
            if (written) {
                ShizukuSettings.setAdbScreenOffHeld(true)
            } else {
                // Nothing else will retry tonight: the one-shot alarm is consumed and the screen is already off.
                scheduleDisableAlarm(app, SystemClock.elapsedRealtime() + SCREEN_OFF_DELAY_MS)
            }
        }

        /** Arms the screen-off alarm for an elapsed-realtime moment, exact when the app may schedule exact alarms. */
        fun scheduleDisableAlarm(context: Context, atElapsedMs: Long) {
            val app = context.applicationContext
            val alarmManager = app.getSystemService(AlarmManager::class.java) ?: return
            val triggerAt = maxOf(atElapsedMs, SystemClock.elapsedRealtime() + 1_000L)
            val pending = disablePendingIntent(app)
            val _ =
                runCatching {
                        if (canSetExact(alarmManager)) {
                            alarmManager.setExactAndAllowWhileIdle(
                                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                                triggerAt,
                                pending,
                            )
                        } else {
                            alarmManager.setAndAllowWhileIdle(
                                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                                triggerAt,
                                pending,
                            )
                        }
                    }
                    .onFailure { Log.event(SettingsWrite(SettingsWriteWhat.FAILED, "adb_screen_off_alarm")) }
        }

        fun cancelDisableAlarm(context: Context) {
            val app = context.applicationContext
            val _ =
                runCatching {
                    app.getSystemService(AlarmManager::class.java)?.cancel(disablePendingIntent(app))
                }
        }

        private fun canSetExact(manager: AlarmManager) =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()

        private fun disablePendingIntent(context: Context): PendingIntent =
            PendingIntent.getBroadcast(
                context.applicationContext,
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
                        val offAt = SystemClock.elapsedRealtime()
                        ShizukuSettings.setAdbScreenOffAt(offAt)
                        scheduleDisableAlarm(context, offAt + SCREEN_OFF_DELAY_MS)
                    }
                    Intent.ACTION_SCREEN_ON,
                    Intent.ACTION_USER_PRESENT -> {
                        ShizukuSettings.setAdbScreenOffAt(0L)
                        cancelDisableAlarm(context)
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
                Log.event(SettingsWrite(SettingsWriteWhat.FAILED, "adb_screen_watch"))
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
        reconcile()
    }

    /**
     * Screen events missed while this process was dead never re-fire, so the persisted state says what to do:
     * held off with the screen on means bring wireless debugging back; inside the delay with the screen off
     * means arm the alarm for what is left of it.
     */
    private fun reconcile() {
        if (!ShizukuSettings.getAdbScreenOff()) return
        val powerManager = getSystemService(PowerManager::class.java) ?: return
        when {
            ShizukuSettings.getAdbScreenOffHeld() -> {
                if (powerManager.isInteractive) handler.postDelayed(enableRunnable, SCREEN_ON_DELAY_MS)
            }
            !powerManager.isInteractive -> {
                val offAt = ShizukuSettings.getAdbScreenOffAt()
                val at =
                    if (offAt > 0L) offAt + SCREEN_OFF_DELAY_MS
                    else SystemClock.elapsedRealtime() + SCREEN_OFF_DELAY_MS
                scheduleDisableAlarm(this, at)
            }
        }
    }

    /** Sticky: the watch is the only thing that knows wireless debugging is being held off. */
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        cancelDisableAlarm(this)
        val _ = runCatching { unregisterReceiver(screenReceiver) }
        scope.cancel()
        // Stopped by hand while wireless debugging was held off: put it back the way it was found.
        if (ShizukuSettings.getAdbScreenOffHeld()) {
            val app = applicationContext
            thread(name = "adb-screen-on") {
                val written = runCatching { app.writeGlobalSetting(ADB_WIFI_KEY, 1) }.getOrDefault(false)
                if (written) {
                    ShizukuSettings.setAdbScreenOffHeld(false)
                    if (!ShizukuSettings.getManuallyStopped()) {
                        val _ =
                            runCatching { ShizukuReceiverStarter.start(app, trigger = StartTrigger.SWITCH) }
                    }
                }
            }
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun enableWireless() {
        scope.launch {
            if (!ShizukuSettings.getAdbScreenOff()) return@launch
            // Only put back what the watch itself turned off; a wireless-off the user chose stays chosen.
            if (!ShizukuSettings.getAdbScreenOffHeld()) return@launch
            val written =
                runCatching { applicationContext.writeGlobalSetting(ADB_WIFI_KEY, 1) }.getOrDefault(false)
            if (!written) return@launch
            ShizukuSettings.setAdbScreenOffHeld(false)
            if (!ShizukuSettings.getManuallyStopped()) {
                val _ =
                    runCatching { ShizukuReceiverStarter.start(applicationContext, trigger = StartTrigger.SWITCH) }
            }
        }
    }

    private fun notification(): Notification {
        val stopIntent =
            PendingIntent.getService(
                this,
                STOP_REQUEST_CODE,
                Intent(this, AdbScreenWatchService::class.java).setAction(ACTION_STOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_system_icon)
            .setContentIntent(pendingActivity(CONTENT_REQUEST_CODE, Intent(this, MainActivity::class.java)))
            .setContentTitle(getString(R.string.adb_screen_watch_title))
            .setContentText(getString(R.string.adb_screen_watch_text))
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, getString(R.string.adb_screen_watch_stop), stopIntent)
            .setOngoing(true)
            .build()
    }
}

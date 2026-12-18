package moe.shizuku.manager.manage

import android.accessibilityservice.AccessibilityServiceInfo
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.os.Bundle
import android.os.SystemClock
import android.view.accessibility.AccessibilityManager
import kotlin.concurrent.thread
import moe.shizuku.manager.log.ErrorClass
import moe.shizuku.manager.log.HidingEvent
import moe.shizuku.manager.log.HidingWhat
import moe.shizuku.manager.log.Log
import moe.shizuku.manager.log.PackageName
import moe.shizuku.manager.users.UserId
import moe.shizuku.manager.users.UserPackage

/**
 * Hides, then opens: the second half of [HidingOpening.restartForLaunch].
 *
 * Started by the shell right after it has stopped the app, and never shown: it is translucent, has no layout and
 * finishes as soon as the app is on its way. It exists because of who may open an app. The watch runs in a service, and
 * the platform does not let a service open an activity; the shell may, but the shell dies the moment the transport it
 * rides is hidden. An activity of this app that is already in front may open another app, and it writes the settings
 * with this app's own WRITE_SECURE_SETTINGS - so it needs nothing that hiding can take away.
 *
 * Exported because the shell starts it, and guarded by DUMP, which the shell holds and an ordinary app cannot: nothing
 * else can make this app hide settings and open something. It also acts only for an app that is on a hiding list.
 */
// Never shown, so not a splash screen: it is a trampoline that finishes as soon as the app is opening.
@SuppressLint("CustomSplashScreen")
class HidingLaunchActivity : Activity() {

    companion object {
        const val EXTRA_PACKAGE = "moe.shizuku.manager.extra.HIDING_PACKAGE"

        /** Absent for a start from before copies were kept apart, which meant the main copy. */
        const val EXTRA_USER = "moe.shizuku.manager.extra.HIDING_USER"
        private const val SETTLE_LIMIT_MS = 3_000L
        private const val SETTLE_POLL_MS = 100L

        /**
         * This user's copy by its launch intent; another user's through [LauncherApps], which may open a profile's apps
         * (a work profile, Island) but not a second full user's.
         */
        internal fun opener(context: Context, app: UserPackage): (() -> Unit)? =
            if (app.user == UserId.self()) {
                context.packageManager.getLaunchIntentForPackage(app.packageName)?.let { launch ->
                    { context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }
            } else {
                val launcher = context.getSystemService(LauncherApps::class.java)
                launcher?.getActivityList(app.packageName, app.user.handle())?.firstOrNull()?.let { activity ->
                    { launcher.startMainActivity(activity.componentName, activity.user, null, null) }
                }
            }

        fun launchable(context: Context, app: UserPackage): Boolean =
            runCatching { opener(context, app) != null }.getOrDefault(false)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val packageName = intent?.getStringExtra(EXTRA_PACKAGE)
        val user = intent?.getIntExtra(EXTRA_USER, UserId.self().value) ?: UserId.self().value
        val app = packageName?.let { UserPackage(UserId(user), it) }
        if (app == null || !Hiding.isListed(app)) {
            finish()
            return
        }

        val open = runCatching { opener(this, app) }.getOrNull()
        if (open == null) {
            finish()
            return
        }

        // The writes are binder calls and the VPN signal may stop a client, so they are kept off
        // the main thread; the opening comes back to it, while this activity is still in front.
        thread(name = "hiding-launch") {
            runCatching { HidingOpening.hideAllFor(app) }.onFailure { note(REOPEN_HIDE_FAILED, app, it) }
            if (Hiding.isAccessibilityHiddenFor(app)) waitForAccessibilityToSettle()
            runOnUiThread {
                runCatching { open() }.onFailure { note(REOPEN_FAILED, app, it) }
                finish()
                @Suppress("DEPRECATION") overridePendingTransition(0, 0)
            }
        }
    }

    /**
     * Waits for the accessibility services to really be gone, up to [SETTLE_LIMIT_MS].
     *
     * Emptying the setting is not the same moment as the services being unbound: the platform reads the setting and
     * tears the services down after, and an app asks the accessibility manager, which answers from what is bound.
     * Reopened straight after the write, a target app still finds the services there - measured: it complained on the
     * reopen and not on the next open a few seconds later. So the reopen waits until the manager agrees.
     */
    private fun waitForAccessibilityToSettle() {
        val manager = getSystemService(AccessibilityManager::class.java) ?: return
        val deadline = SystemClock.elapsedRealtime() + SETTLE_LIMIT_MS
        while (SystemClock.elapsedRealtime() < deadline) {
            val settled =
                runCatching {
                        !manager.isEnabled &&
                            manager
                                .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
                                .isEmpty()
                    }
                    .getOrDefault(true)
            if (settled) return
            SystemClock.sleep(SETTLE_POLL_MS)
        }
        Log.event(HidingEvent(ACCESSIBILITY_STILL_BOUND))
    }

    private fun note(what: HidingWhat, app: UserPackage, error: Throwable) =
        Log.event(HidingEvent(what, app = PackageName(app.packageName), error = ErrorClass.of(error)))
}

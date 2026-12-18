package moe.shizuku.manager.manage

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import moe.shizuku.manager.ShizukuApplication
import moe.shizuku.manager.users.UserId
import moe.shizuku.manager.users.UserPackage

object HidingCloses {

    /**
     * Needs DUMP, without which the exit records come back empty. The records are this user's only, so another user's
     * copy is never seen closed and its hold runs out instead.
     */
    private fun userCloseSince(app: UserPackage, sinceMillis: Long): Long? {
        if (sinceMillis == 0L || app.user != UserId.self()) return null

        return runCatching {
                val manager =
                    ShizukuApplication.application.getSystemService(ActivityManager::class.java) ?: return null
                val exits =
                    manager
                        .getHistoricalProcessExitReasons(app.packageName, 0, EXIT_RECORDS)
                        .filter { info -> info.reason == ApplicationExitInfo.REASON_USER_REQUESTED }
                        .map { it.timestamp }
                // A restart's force-stop is recorded as the user's request.
                managerStops.latestUserExit(app, exits, sinceMillis)
            }
            .getOrNull()
    }

    /** Enough to see past a memory kill and restart. */
    private const val EXIT_RECORDS = 5

    @Volatile private var userClose: Pair<UserPackage, Long>? = null

    fun takeUserClose(): Pair<UserPackage, Long>? = userClose.also { userClose = null }

    /** Kept until reopened; unlike [userClose] not taken, as both the hide and the restart consult it. */
    @Volatile private var closedApp: Pair<UserPackage, Long>? = null

    fun mayActFor(app: UserPackage): Boolean =
        openedAgainSinceClose(app, closedApp, HidingForeground.foregroundResumedAt)

    /**
     * A recents swipe may leave no pause, so a closed app can still be named in front; a live read ([resumedAt] null)
     * cannot.
     */
    internal fun openedAgainSinceClose(
        app: UserPackage,
        closed: Pair<UserPackage, Long>?,
        resumedAt: Long?,
    ): Boolean = closed == null || closed.first != app || resumedAt == null || resumedAt > closed.second

    /** Kept past the hide's end: the reset baseline would otherwise let the stale report hide everything again. */
    internal fun forgetCloseOnceReopened(foreground: UserPackage?) {
        val closed = closedApp ?: return
        if (
            foreground == closed.first &&
                openedAgainSinceClose(closed.first, closed, HidingForeground.foregroundResumedAt)
        ) {
            closedApp = null
        }
    }

    internal val managerStops = Hiding.ManagerStops()

    internal fun recordClose(app: UserPackage, sinceMillis: Long): Long? {
        val closedAt = userCloseSince(app, sinceMillis) ?: return null
        val close = app to closedAt
        closedApp = close
        userClose = close
        return closedAt
    }
}

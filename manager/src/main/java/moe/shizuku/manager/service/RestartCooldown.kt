package moe.shizuku.manager.service

import java.util.concurrent.atomic.AtomicLong

/**
 * Two restarts within [windowMs] of each other are one outage: the second waits for the window to end, then looks
 * again.
 *
 * Waiting used to mean skipping. A death inside the window was left to the recovery poll, up to half a minute later,
 * and on a phone that roams between two access points the platform turns wireless debugging off at every roam, taking
 * the server with it, often within seconds of the last restart: each such death stayed down for most of a minute. So
 * the window still keeps restarts at most one per [windowMs], and the watchdog looks again when it ends.
 */
class RestartCooldown(private val windowMs: Long) {

    /** Zero until the first restart. */
    private val lastAt = AtomicLong(0L)

    /** A restart was made at [now] (an elapsed-realtime stamp). */
    fun restarted(now: Long) {
        lastAt.set(now)
    }

    /** Null when a restart may be made at [now]; else how long until one may. */
    fun remainingMs(now: Long): Long? {
        val at = lastAt.get()
        if (at == 0L) return null
        val left = at + windowMs - now
        return left.takeIf { it > 0 }
    }
}

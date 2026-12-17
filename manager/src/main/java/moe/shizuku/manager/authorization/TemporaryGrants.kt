package moe.shizuku.manager.authorization

import java.time.Instant
import java.time.ZoneId
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import moe.shizuku.manager.log.ClientEvent
import moe.shizuku.manager.log.ErrorClass
import moe.shizuku.manager.log.Log
import rikka.shizuku.Shizuku
import rikka.shizuku.server.ServerConstants

private const val MINUTE_MS = 60_000L
private const val MINUTES_PER_HOUR = 60L
private const val MAX_HOUR_OF_DAY = 23
private const val MAX_MINUTE_OF_HOUR = 59

internal val MAX_TEMPORARY_GRANT_DURATION = 24.hours

sealed interface GrantLifetime {
    data object Permanent : GrantLifetime

    data class Timed(val duration: Duration) : GrantLifetime {
        init {
            require(duration.isPositive() && duration.isFinite() && duration <= MAX_TEMPORARY_GRANT_DURATION) {
                "Temporary grant duration must be positive and at most $MAX_TEMPORARY_GRANT_DURATION: $duration"
            }
        }
    }
}

/** A permission prompt waiting on an answer: the process that asked, and the code to answer it with. */
data class PromptReply(val pid: Int, val requestCode: Int)

/** The server's timed grants: issued here, enforced and expired by the server. */
object TemporaryGrants {

    /** No prompt waits for the grant: the server reads a pid of 0 or less so. */
    private const val NO_PROMPT = -1

    /** Issues a server-enforced timed grant, and answers [prompt] with it when one waits. */
    // A binder call rethrows whatever the server threw; false is the answer to any failure.
    @Suppress("TooGenericExceptionCaught")
    fun grant(uid: Int, lifetime: GrantLifetime.Timed, prompt: PromptReply?): Boolean {
        if (Shizuku.binder == null) return false
        return try {
            serverTransact(
                ServerConstants.BINDER_TRANSACTION_SET_TEMPORARY_GRANT,
                {
                    writeInt(uid)
                    writeLong(lifetime.duration.inWholeMilliseconds)
                    writeInt(prompt?.pid ?: NO_PROMPT)
                    writeInt(prompt?.requestCode ?: NO_PROMPT)
                },
            ) { reply ->
                reply.readInt() == 1
            }
        } catch (e: Exception) {
            Log.event(ClientEvent(PERMISSION_RESULT_FAILED, error = ErrorClass.of(e)))
            false
        }
    }

    /** Active server-enforced temporary grant wall-clock expiry timestamps keyed by uid. */
    // A binder call rethrows whatever the server threw; an empty map is the answer to any failure.
    @Suppress("TooGenericExceptionCaught")
    fun expiries(): Map<Int, Long> {
        if (Shizuku.binder == null) return emptyMap()
        return try {
            serverTransact(ServerConstants.BINDER_TRANSACTION_GET_TEMPORARY_GRANTS, {}) { reply ->
                val uids = reply.createIntArray() ?: IntArray(0)
                val expiries = reply.createLongArray() ?: LongArray(0)
                val count = minOf(uids.size, expiries.size)
                buildMap(count) {
                    for (i in 0 until count) {
                        put(uids[i], expiries[i])
                    }
                }
            }
        } catch (_: Exception) {
            emptyMap()
        }
    }
}

/** Preset offered beside permanent and "Until…" choices. */
enum class TemporaryGrantPreset(val lifetime: GrantLifetime.Timed) {
    FIVE_MINUTES(GrantLifetime.Timed(5.minutes))
}

/**
 * Next wall-clock instant matching [hourOfDay]:[minute] in [zone], strictly after [nowMs]. If that time has already
 * passed today (or equals the current minute), it rolls over to tomorrow.
 */
internal fun expiryAtTimeOfDay(
    nowMs: Long,
    hourOfDay: Int,
    minute: Int,
    zone: ZoneId = ZoneId.systemDefault(),
): Long {
    require(hourOfDay in 0..MAX_HOUR_OF_DAY) { "Hour must be in 0..23: $hourOfDay" }
    require(minute in 0..MAX_MINUTE_OF_HOUR) { "Minute must be in 0..59: $minute" }
    val now = Instant.ofEpochMilli(nowMs).atZone(zone)
    val today = now.withHour(hourOfDay).withMinute(minute).withSecond(0).withNano(0)
    val target = if (today.isAfter(now)) today else today.plusDays(1)
    return target.toInstant().toEpochMilli()
}

sealed interface RemainingTime {
    data class Minutes(val value: Int) : RemainingTime {
        init {
            require(value > 0) { "Remaining minutes must be positive: $value" }
        }
    }

    data class Hours(val value: Int) : RemainingTime {
        init {
            require(value > 0) { "Remaining hours must be positive: $value" }
        }
    }
}

/** Rounds up to whole minutes (or hours above 59 min) so a grant with seconds left does not read as expired. */
internal fun remainingTime(expiryMs: Long, nowMs: Long): RemainingTime? {
    if (expiryMs <= nowMs) return null
    val leftMs = expiryMs - nowMs
    val wholeMinutes = leftMs / MINUTE_MS
    val minutes = if (leftMs % MINUTE_MS == 0L) wholeMinutes else wholeMinutes + 1L
    return if (minutes < MINUTES_PER_HOUR) {
        RemainingTime.Minutes(minutes.toInt())
    } else {
        val wholeHours = minutes / MINUTES_PER_HOUR
        val hours = if (minutes % MINUTES_PER_HOUR == 0L) wholeHours else wholeHours + 1L
        RemainingTime.Hours(hours.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
    }
}

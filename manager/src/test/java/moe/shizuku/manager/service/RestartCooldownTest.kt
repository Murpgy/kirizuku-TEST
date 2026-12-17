package moe.shizuku.manager.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The cooldown keeps the watchdog's restarts at most one per window, and says when the next may go, so a death inside
 * it is looked at again when it ends rather than left to the recovery poll.
 */
class RestartCooldownTest {

    @Test
    fun `before any restart one may go at once`() {
        val cooldown = RestartCooldown(windowMs = 15_000)

        assertNull(cooldown.remainingMs(1_000))
    }

    @Test
    fun `inside the window it says how long is left`() {
        val cooldown = RestartCooldown(windowMs = 15_000)

        cooldown.restarted(100_000)

        assertEquals(15_000L, cooldown.remainingMs(100_000))
        assertEquals(4_000L, cooldown.remainingMs(111_000))
    }

    @Test
    fun `at the window's end a restart may go again`() {
        val cooldown = RestartCooldown(windowMs = 15_000)

        cooldown.restarted(100_000)

        assertNull(cooldown.remainingMs(115_000))
        assertNull(cooldown.remainingMs(200_000))
    }

    @Test
    fun `each restart starts the window again`() {
        val cooldown = RestartCooldown(windowMs = 15_000)

        cooldown.restarted(100_000)
        cooldown.restarted(120_000)

        assertEquals(10_000L, cooldown.remainingMs(125_000))
    }
}

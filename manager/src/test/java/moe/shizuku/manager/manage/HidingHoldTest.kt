package moe.shizuku.manager.manage

import android.app.usage.UsageEvents
import moe.shizuku.manager.manage.HidingForeground.TopActivity
import moe.shizuku.manager.users.UserId
import moe.shizuku.manager.users.UserPackage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The rules that decide how long a hide is held around a restart. Each of these going wrong ends the same way: the
 * settings come back while the app is on screen, or the app is killed again.
 */
class HidingHoldTest {

    private val resumed = UsageEvents.Event.ACTIVITY_RESUMED
    private val paused = UsageEvents.Event.ACTIVITY_PAUSED

    private val owner = UserId(0)
    private val target = UserPackage(owner, "target")
    private val manager = UserPackage(owner, "manager")
    private val workTarget = UserPackage(UserId(13), "target")

    private fun app(name: String) = UserPackage(owner, name)

    // ---- when the app came to the front ---------------------------------------------

    @Test
    fun `a resume records when the app came to the front`() {
        val top = HidingForeground.foldForegroundEvent(null, resumed, "target", ".Main", 1_000L)
        assertEquals(1_000L, top?.resumedAt)
    }

    @Test
    fun `another activity of the app pausing keeps when it came to the front`() {
        val start = TopActivity("target", ".Main", 1_000L)
        val top = HidingForeground.foldForegroundEvent(start, paused, "target", ".Splash", 2_000L)
        assertEquals(1_000L, top?.resumedAt)
    }

    // ---- releasing the opening hold -------------------------------------------------

    @Test
    fun `a foreground report from before the restart does not release the hold`() {
        assertFalse(HidingOpening.openingSeen(target, 1_000L, target, 900L))
    }

    @Test
    fun `the app resumed after the restart releases the hold`() {
        assertTrue(HidingOpening.openingSeen(target, 1_000L, target, 1_100L))
    }

    @Test
    fun `a live foreground read with no time releases the hold`() {
        assertTrue(HidingOpening.openingSeen(target, 1_000L, target, null))
    }

    @Test
    fun `another app in front does not release the hold`() {
        assertFalse(HidingOpening.openingSeen(target, 1_000L, manager, 1_100L))
    }

    @Test
    fun `another user's copy of the app in front releases the hold, as the hook could not tell which was starting`() {
        assertTrue(HidingOpening.openingSeen(workTarget, 1_000L, target, 1_100L))
        assertTrue(HidingOpening.openingSeen(target, 1_000L, workTarget, null))
    }

    // ---- the restart marker ---------------------------------------------------------

    @Test
    fun `the marker stays while the restarted app is in front`() {
        assertEquals(target, HidingOpening.restartMarkerAfter(target, target, manager))
    }

    @Test
    fun `the marker stays while the manager's launch activity is in front`() {
        assertEquals(target, HidingOpening.restartMarkerAfter(target, manager, manager))
    }

    @Test
    fun `the marker stays when nothing is named in front`() {
        assertEquals(target, HidingOpening.restartMarkerAfter(target, null, manager))
    }

    @Test
    fun `the marker goes when another app comes to the front`() {
        assertNull(HidingOpening.restartMarkerAfter(target, app("launcher"), manager))
    }

    @Test
    fun `the marker goes when another user's copy comes to the front`() {
        assertNull(HidingOpening.restartMarkerAfter(target, workTarget, manager))
    }

    // ---- acting for an app the user closed ------------------------------------------

    @Test
    fun `an app nobody closed may be restarted`() {
        assertTrue(HidingCloses.openedAgainSinceClose(target, null, 1_000L))
    }

    @Test
    fun `a close of another app does not hold this one back`() {
        assertTrue(HidingCloses.openedAgainSinceClose(target, app("other") to 5_000L, 1_000L))
    }

    @Test
    fun `a close of another user's copy does not hold this one back`() {
        assertTrue(HidingCloses.openedAgainSinceClose(target, workTarget to 5_000L, 1_000L))
    }

    @Test
    fun `a closed app still named in front is not restarted`() {
        assertFalse(HidingCloses.openedAgainSinceClose(target, target to 5_000L, 1_000L))
    }

    @Test
    fun `a closed app still named in front after the hide was reset is not acted for`() {
        // The pass that restored the settings reset the hide's start, so the exit records no
        // longer say the app was closed; the close itself has to.
        assertFalse(HidingCloses.openedAgainSinceClose(target, target to 5_000L, 4_000L))
    }

    @Test
    fun `a closed app opened again is restarted`() {
        assertTrue(HidingCloses.openedAgainSinceClose(target, target to 5_000L, 6_000L))
    }

    @Test
    fun `a live foreground read after a close may restart`() {
        assertTrue(HidingCloses.openedAgainSinceClose(target, target to 5_000L, null))
    }

    // ---- stops the manager made -----------------------------------------------------

    @Test
    fun `a stop of one app is not forgotten when another app is stopped`() {
        val stops = Hiding.ManagerStops()
        stops.record(app("a"), 1_000L)
        stops.record(app("b"), 2_000L)
        assertEquals(emptyList<Long>(), stops.userExits(app("a"), listOf(1_500L)))
        assertEquals(emptyList<Long>(), stops.userExits(app("b"), listOf(2_000L)))
    }

    @Test
    fun `an exit far from any stop of ours is the user's`() {
        val stops = Hiding.ManagerStops()
        stops.record(app("a"), 1_000L)
        assertEquals(listOf(10_000L), stops.userExits(app("a"), listOf(10_000L)))
        assertEquals(listOf(1_000L), stops.userExits(app("c"), listOf(1_000L)))
    }

    @Test
    fun `a stop of ours accounts for its own exit and no other`() {
        val stops = Hiding.ManagerStops()
        stops.record(app("a"), 1_000L)
        // The force-stop's exit, and the user closing the reopened app a moment later.
        assertEquals(listOf(2_500L), stops.userExits(app("a"), listOf(1_050L, 2_500L)))
    }

    @Test
    fun `each stop of ours accounts for one exit`() {
        val stops = Hiding.ManagerStops()
        stops.record(app("a"), 1_000L)
        stops.record(app("a"), 20_000L)
        assertEquals(emptyList<Long>(), stops.userExits(app("a"), listOf(20_100L, 1_100L)))
    }

    @Test
    fun `exits with no stop of ours are all the user's`() {
        val stops = Hiding.ManagerStops()
        stops.record(app("a"), 1_000L)
        assertEquals(listOf(10_000L, 12_000L), stops.userExits(app("a"), listOf(10_000L, 12_000L)))
        assertEquals(listOf(1_000L), stops.userExits(app("b"), listOf(1_000L)))
    }

    @Test
    fun `a stop of another user's copy does not account for this copy's exit`() {
        val stops = Hiding.ManagerStops()
        stops.record(workTarget, 1_000L)
        assertEquals(listOf(1_050L), stops.userExits(target, listOf(1_050L)))
    }

    @Test
    fun `the restart's own exit is matched even when it came before the hide began`() {
        val stops = Hiding.ManagerStops()
        stops.record(app("a"), 1_000L)
        // The stop's exit at 1 050 predates the hide (1 500); the user's close at 2 500 does not.
        // Filtering by the hide's start first left the stop free to take the user's close.
        assertEquals(2_500L, stops.latestUserExit(app("a"), listOf(1_050L, 2_500L), 1_500L))
    }

    @Test
    fun `exits before the hide began are not the user's close`() {
        val stops = Hiding.ManagerStops()
        assertEquals(null, stops.latestUserExit(app("a"), listOf(1_000L), 1_500L))
    }

    @Test
    fun `a stop that did not happen is forgotten`() {
        val stops = Hiding.ManagerStops()
        stops.record(app("a"), 1_000L)
        stops.forget(app("a"), 1_000L)
        assertEquals(listOf(1_050L), stops.userExits(app("a"), listOf(1_050L)))
    }

    @Test
    fun `clearing forgets every stop`() {
        val stops = Hiding.ManagerStops()
        stops.record(app("a"), 1_000L)
        stops.clear()
        assertEquals(listOf(1_000L), stops.userExits(app("a"), listOf(1_000L)))
    }
}

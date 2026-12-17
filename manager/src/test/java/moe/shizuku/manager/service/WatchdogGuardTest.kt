package moe.shizuku.manager.service

import moe.shizuku.manager.utils.ShizukuStateMachine.State
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A forced start expects a death only when it has a server to bring down. The watchdog's own restart after a death has
 * none, and the mark it used to set swallowed the new server's next real death: on a phone roaming between access
 * points the next roam took that server down a second after it came up, and nothing restarted it for half a minute.
 */
class WatchdogGuardTest {

    @Test
    fun `a running server is replaced, so its death is expected`() {
        assertTrue(WatchdogGuard.replacesServer(State.RUNNING, binderAlive = true))
        // Its binder already gone, before the state machine heard: the death is still on its way
        assertTrue(WatchdogGuard.replacesServer(State.RUNNING, binderAlive = false))
    }

    @Test
    fun `a server whose binder answers is replaced, whatever the state machine last saw`() {
        assertTrue(WatchdogGuard.replacesServer(State.STOPPED, binderAlive = true))
    }

    @Test
    fun `with no server up there is no death to expect`() {
        for (state in listOf(State.STOPPED, State.CRASHED, State.STARTING, State.STOPPING)) {
            assertFalse(state.name, WatchdogGuard.replacesServer(state, binderAlive = false))
        }
    }
}

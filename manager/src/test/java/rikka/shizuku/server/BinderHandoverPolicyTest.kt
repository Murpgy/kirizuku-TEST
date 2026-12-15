package rikka.shizuku.server

import kirizuku.log.BinderTrigger
import kirizuku.log.Handover
import org.junit.Assert.assertEquals
import org.junit.Test

class BinderHandoverPolicyTest {

    @Test
    fun `app started never force-stops the manager regardless of handover outcome`() {
        Handover.entries.forEach { outcome ->
            assertEquals(
                ManagerHandoverAction.DONE,
                decideManagerRetry(BinderTrigger.APP_STARTED, outcome, managerAlreadyAttached = false),
            )
            assertEquals(
                ManagerHandoverAction.DONE,
                decideManagerRetry(BinderTrigger.APP_STARTED, outcome, managerAlreadyAttached = true),
            )
        }
    }

    @Test
    fun `start retries with force-stop only when handover did not succeed and manager is not attached`() {
        assertEquals(
            ManagerHandoverAction.FORCE_STOP_AND_RETRY,
            decideManagerRetry(BinderTrigger.START, Handover.FAILED, managerAlreadyAttached = false),
        )
        assertEquals(
            ManagerHandoverAction.FORCE_STOP_AND_RETRY,
            decideManagerRetry(BinderTrigger.START, Handover.NO_PROVIDER, managerAlreadyAttached = false),
        )
        assertEquals(
            ManagerHandoverAction.DONE,
            decideManagerRetry(BinderTrigger.START, Handover.TAKEN, managerAlreadyAttached = false),
        )
        assertEquals(
            ManagerHandoverAction.DONE,
            decideManagerRetry(BinderTrigger.START, Handover.FAILED, managerAlreadyAttached = true),
        )
    }

    @Test
    fun `unlocked trigger never force-stops the manager`() {
        assertEquals(
            ManagerHandoverAction.DONE,
            decideManagerRetry(BinderTrigger.UNLOCKED, Handover.FAILED, managerAlreadyAttached = false),
        )
    }
}

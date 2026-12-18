package moe.shizuku.manager.manage

import moe.shizuku.manager.utils.RecordingShell
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which commands an app-op write runs: `appops set` exits 0 even when nothing changed, so the read-back decides. */
class AppOpsShellTest {

    private val set = "cmd appops set com.example.app RUN_ANY_IN_BACKGROUND deny"
    private val get = "cmd appops get com.example.app RUN_ANY_IN_BACKGROUND"

    @Test
    fun `blocking an op sets it and reads it back`() {
        val shell = RecordingShell { if (it == get) "RUN_ANY_IN_BACKGROUND: deny" else null }

        val applied = AppOps.setOpBlocked("com.example.app", "RUN_ANY_IN_BACKGROUND", blocked = true, shell = shell)

        assertTrue(applied)
        assertEquals(listOf(set, get), shell.commands)
    }

    @Test
    fun `a write the platform ignored is reported as not applied`() {
        val shell = RecordingShell { if (it == get) "RUN_ANY_IN_BACKGROUND: allow" else null }

        assertFalse(AppOps.setOpBlocked("com.example.app", "RUN_ANY_IN_BACKGROUND", blocked = true, shell = shell))
    }
}

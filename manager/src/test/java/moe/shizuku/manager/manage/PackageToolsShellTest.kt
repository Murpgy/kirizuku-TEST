package moe.shizuku.manager.manage

import moe.shizuku.manager.users.UserId
import moe.shizuku.manager.users.UserPackage
import moe.shizuku.manager.utils.RecordingShell
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which user a package command acts in: without `--user`, `am force-stop` stops the app in every user. */
class PackageToolsShellTest {

    @Test
    fun `stopping a work copy stops it in its own user only`() {
        val shell = RecordingShell()

        assertTrue(PackageTools.forceStop(UserPackage(UserId(13), "com.bank"), shell))
        assertEquals(listOf("am force-stop --user 13 com.bank"), shell.commands)
    }
}

package moe.shizuku.manager.manage

import moe.shizuku.manager.users.UserId
import moe.shizuku.manager.users.UserPackage
import moe.shizuku.manager.utils.RecordingShell
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which user a package command acts in: without `--user`, `am force-stop` stops the app in every user. */
class PackageToolsShellTest {

    private val workBank = UserPackage(UserId(13), "com.bank")

    @Test
    fun `stopping a work copy stops it in its own user only`() {
        val shell = RecordingShell()

        assertTrue(PackageTools.forceStop(workBank, shell))
        assertEquals(listOf("am force-stop --user 13 com.bank"), shell.commands)
    }

    @Test
    fun `clearing a work copy's data clears it in its own user only`() {
        val shell = RecordingShell()

        assertTrue(PackageTools.clearData(workBank, shell))
        assertEquals(listOf("pm clear --user 13 com.bank"), shell.commands)
    }

    @Test
    fun `suspending and unsuspending a work copy names its user`() {
        val shell = RecordingShell()

        PackageTools.setSuspended(workBank, suspended = true, shell = shell)
        PackageTools.setSuspended(workBank, suspended = false, shell = shell)
        assertEquals(listOf("pm suspend --user 13 com.bank", "pm unsuspend --user 13 com.bank"), shell.commands)
    }

    @Test
    fun `a work copy's standby bucket is set and read back in its own user`() {
        val shell = RecordingShell { if (it == "am get-standby-bucket --user 13 com.bank") "40" else null }

        assertTrue(PackageTools.setBucket(workBank, StandbyBucket.RARE, shell))
        assertEquals(
            listOf("am set-standby-bucket --user 13 com.bank rare", "am get-standby-bucket --user 13 com.bank"),
            shell.commands,
        )
    }
}

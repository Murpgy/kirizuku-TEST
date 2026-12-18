package moe.shizuku.manager.manage

import moe.shizuku.manager.users.UserId
import moe.shizuku.manager.users.UserPackage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Filtering stale firewall entries for apps that have been uninstalled. */
class FirewallBlockedTest {

    private val owner = UserId(0)
    private val work = UserId(10)

    private val installed = UserPackage(owner, "com.example.installed")
    private val uninstalled = UserPackage(owner, "com.example.uninstalled")
    private val other = UserPackage(owner, "com.example.other")
    private val workApp = UserPackage(work, "com.example.work")

    @Test
    fun `uninstalled apps are dropped from the recorded firewall set for enumerated users`() {
        val active =
            FirewallList.installedFirewallBlocked(
                recorded = setOf(installed, uninstalled, workApp),
                installed = setOf(installed, workApp, other),
                enumeratedUsers = setOf(owner, work),
            )

        assertEquals(setOf(installed, workApp), active)
    }

    @Test
    fun `work profile entries are preserved when only the primary user listing succeeded`() {
        val active =
            FirewallList.installedFirewallBlocked(
                recorded = setOf(installed, uninstalled, workApp),
                installed = setOf(installed, other),
                enumeratedUsers = setOf(owner),
            )

        assertEquals(setOf(installed, workApp), active)
    }

    @Test
    fun `recorded firewall entries are kept when no user enumeration succeeded`() {
        val recorded = setOf(UserPackage(owner, "com.example.hidden"), workApp)
        val active =
            FirewallList.installedFirewallBlocked(
                recorded = recorded,
                installed = emptySet(),
                enumeratedUsers = emptySet(),
            )

        assertEquals(recorded, active)
    }

    @Test
    fun `entries for a deleted profile are dropped`() {
        val active =
            FirewallList.installedFirewallBlocked(
                recorded = setOf(installed, workApp),
                installed = setOf(installed),
                enumeratedUsers = setOf(owner),
                deletedUsers = setOf(work),
            )

        assertEquals(setOf(installed), active)
    }

    @Test
    fun `a deleted profile is dropped even when no package listing succeeded`() {
        val active =
            FirewallList.installedFirewallBlocked(
                recorded = setOf(workApp),
                installed = emptySet(),
                enumeratedUsers = emptySet(),
                deletedUsers = setOf(work),
            )

        assertEquals(emptySet<UserPackage>(), active)
    }

    @Test
    fun `entries for a profile that still exists are kept`() {
        val active =
            FirewallList.installedFirewallBlocked(
                recorded = setOf(installed, workApp),
                installed = setOf(installed),
                enumeratedUsers = setOf(owner),
                deletedUsers = emptySet(),
            )

        assertEquals(setOf(installed, workApp), active)
    }

    @Test
    fun `pruning preserves entries recorded while enumeration was running`() {
        val added = UserPackage(owner, "com.example.added")
        val updated =
            FirewallList.applyFirewallPrune(
                current = setOf(installed, uninstalled, added),
                recordedBefore = setOf(installed, uninstalled),
                activeAfter = setOf(installed),
            )

        assertEquals(setOf(installed, added), updated)
    }

    @Test
    fun `unblocking a missing uid succeeds only when absence is confirmed`() {
        assertTrue(AppFirewall.unblockMissingUidApplied(blocked = false, confirmedAbsent = true))
        assertFalse(AppFirewall.unblockMissingUidApplied(blocked = true, confirmedAbsent = true))
        assertFalse(AppFirewall.unblockMissingUidApplied(blocked = false, confirmedAbsent = false))
        assertFalse(AppFirewall.unblockMissingUidApplied(blocked = true, confirmedAbsent = false))
    }
}

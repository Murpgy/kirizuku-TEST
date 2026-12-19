package moe.shizuku.manager.manage

import moe.shizuku.manager.users.UserId
import moe.shizuku.manager.users.UserPackage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Which blocked apps have to be blocked again.
 *
 * The platform is the authority on what is still blocked, so the question is only ever asked of the apps this app
 * recorded: a full reboot clears the platform's side of it, a soft reboot does the same while leaving the kernel alone,
 * and either way what matters is the state rather than what caused it. Getting this wrong in one direction leaves
 * blocked apps online, and in the other re-blocks an app the user has just unblocked from somewhere else.
 */
class ReapplyTest {

    private fun app(packageName: String): UserPackage = UserPackage(UserId(0), packageName)

    @Test
    fun `a recorded block the platform has lost is put back`() {
        val gone =
            AppFirewall.toReapply(
                recorded = setOf(app("com.example.blocked")),
                installed = setOf(app("com.example.blocked"), app("com.example.other")),
                blockedNow = { false },
            )

        assertEquals(setOf(app("com.example.blocked")), gone)
    }

    @Test
    fun `a block that is still in place is left alone`() {
        val gone =
            AppFirewall.toReapply(
                recorded = setOf(app("com.example.blocked")),
                installed = setOf(app("com.example.blocked")),
                blockedNow = { true },
            )

        assertTrue(gone.isEmpty())
    }

    @Test
    fun `an app that is no longer installed is not asked about`() {
        val gone =
            AppFirewall.toReapply(
                recorded = setOf(app("com.example.gone")),
                installed = setOf(app("com.example.other")),
                blockedNow = { false },
            )

        assertTrue(gone.isEmpty())
    }

    @Test
    fun `only the ones that are missing are put back`() {
        val gone =
            AppFirewall.toReapply(
                recorded = setOf(app("com.example.gone"), app("com.example.kept"), app("com.example.lost")),
                installed = setOf(app("com.example.kept"), app("com.example.lost"), app("com.example.unrelated")),
                blockedNow = { it == app("com.example.kept") },
            )

        assertEquals(setOf(app("com.example.lost")), gone)
    }

    @Test
    fun `nothing recorded is nothing to do`() {
        val gone =
            AppFirewall.toReapply(
                recorded = emptySet(),
                installed = setOf(app("com.example.app")),
                blockedNow = { false },
            )

        assertTrue(gone.isEmpty())
    }
}

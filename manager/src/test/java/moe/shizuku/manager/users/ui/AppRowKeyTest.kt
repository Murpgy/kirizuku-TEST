package moe.shizuku.manager.users.ui

import moe.shizuku.manager.users.UserId
import moe.shizuku.manager.users.UserPackage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * The key an app row is identified by, and the user that row belongs to.
 *
 * The key is not cosmetic. A list built from every user's packages holds the same package twice as soon as a phone has
 * a work profile, a Secure Folder, or an app like Island - which is the crash reported as issue #42, on the Apps tab,
 * naming `com.oasisfeng.island.fdroid`: two rows with one key, and a LazyColumn throws before it draws either.
 *
 * The user is what keeps those two rows from being indistinguishable, since they are two grants: one for the app inside
 * the profile and one for the app outside it.
 */
class AppRowKeyTest {

    private val owner = UserId(0)
    private val work = UserId(10)

    private fun name(id: UserId): String = if (id == work) "Work" else "user ${id.value}"

    @Test
    fun `one package for two users gets two keys`() {
        assertNotEquals(
            UserPackage(owner, "com.example.app").rowKey(),
            UserPackage(work, "com.example.app").rowKey(),
        )
    }

    @Test
    fun `one package for one user gets the same key`() {
        assertEquals(UserPackage(owner, "com.example.app").rowKey(), UserPackage(owner, "com.example.app").rowKey())
    }

    @Test
    fun `two packages under one user do not collide`() {
        assertNotEquals(UserPackage(owner, "com.example.one").rowKey(), UserPackage(owner, "com.example.two").rowKey())
    }

    @Test
    fun `a row says nothing about the user when it is the reader's own`() {
        assertEquals(
            "com.example.app",
            withUserOf(UserPackage(owner, "com.example.app"), "com.example.app", owner, ::name),
        )
    }

    @Test
    fun `a row names the user when the app belongs to another profile`() {
        assertEquals(
            "com.example.app  \u00b7  Work",
            withUserOf(UserPackage(work, "com.example.app"), "com.example.app", owner, ::name),
        )
        assertEquals("Bank  \u00b7  user 0", withUserOf(UserPackage(owner, "com.bank"), "Bank", self = work, ::name))
    }
}

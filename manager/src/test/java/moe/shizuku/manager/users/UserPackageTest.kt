package moe.shizuku.manager.users

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UserPackageTest {

    private val owner = UserId(0)
    private val island = UserId(13)

    @Test
    fun `the copy in the user running kirizuku is stored as the bare package, as records before users were`() {
        assertEquals("com.example", UserPackage(owner, "com.example").stored(self = owner))
        assertEquals(UserPackage(owner, "com.example"), UserPackage.parse("com.example", self = owner))
    }

    @Test
    fun `a command names its user as the shell expects it`() {
        assertEquals("--user 13", island.shellArg())
    }

    @Test
    fun `another user's copy is stored with its user in front`() {
        assertEquals("13:com.example", UserPackage(island, "com.example").stored(self = owner))
        assertEquals(UserPackage(island, "com.example"), UserPackage.parse("13:com.example", self = owner))
    }

    @Test
    fun `a record names the user running kirizuku, whichever user that is`() {
        assertEquals(UserPackage(island, "com.example"), UserPackage.parse("com.example", self = island))
        assertEquals("0:com.example", UserPackage(owner, "com.example").stored(self = island))
    }

    @Test
    fun `a record that names no package is not one`() {
        assertNull(UserPackage.parse("", self = owner))
        assertNull(UserPackage.parse("13:", self = owner))
        assertNull(UserPackage.parse("work:com.example", self = owner))
    }

    @Test
    fun `a uid names its user`() {
        assertEquals(UserPackage(island, "com.example"), UserPackage.ofUid(13 * 100_000 + 10_123, "com.example"))
        assertEquals(UserPackage(owner, "com.example"), UserPackage.ofUid(10_123, "com.example"))
    }
}

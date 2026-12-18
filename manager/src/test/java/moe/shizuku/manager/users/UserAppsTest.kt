package moe.shizuku.manager.users

import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Every user's installed apps, assembled from what each user's listing returned. */
class UserAppsTest {

    private val owner = UserId(0)
    private val island = UserId(13)

    private fun app(packageName: String): PackageInfo =
        PackageInfo().also { info ->
            info.packageName = packageName
            info.applicationInfo = ApplicationInfo()
        }

    @Test
    fun `copies are keyed by the user each was listed for`() {
        val main = app("com.bank")
        val work = app("com.bank")

        assertEquals(
            mapOf(UserPackage(owner, "com.bank") to main, UserPackage(island, "com.bank") to work),
            copiesOf(mapOf(owner to listOf(main), island to listOf(work))),
        )
    }

    @Test
    fun `a package listed twice for one user is one copy`() {
        val first = app("com.bank")

        assertEquals(
            mapOf(UserPackage(owner, "com.bank") to first),
            copiesOf(mapOf(owner to listOf(first, app("com.bank")))),
        )
    }

    @Test
    fun `a user whose listing failed or came back empty is skipped, and the others stay`() {
        val main = app("com.a")

        assertEquals(
            mapOf(UserPackage(owner, "com.a") to main),
            copiesOf(mapOf(owner to listOf(main), island to null, UserId(10) to emptyList())),
        )
    }

    @Test
    fun `when no user's listing came back there is nothing to assemble`() {
        assertNull(copiesOf(mapOf(owner to null, island to emptyList())))
        assertNull(copiesOf(emptyMap()))
    }
}

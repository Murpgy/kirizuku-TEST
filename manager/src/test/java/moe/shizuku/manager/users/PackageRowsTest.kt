package moe.shizuku.manager.users

import org.junit.Assert.assertEquals
import org.junit.Test

/** Settings kept per package (force dark, rotation) list one row per package, saying which other users have it. */
class PackageRowsTest {

    private val owner = UserId(0)
    private val work = UserId(10)
    private val island = UserId(13)

    @Test
    fun `a package only in this user is one row with no other users`() {
        assertEquals(
            listOf(PackageRow(UserPackage(owner, "com.a"), emptyList())),
            packageRows(listOf(UserPackage(owner, "com.a")), self = owner),
        )
    }

    @Test
    fun `copies in several users fold into this user's row, naming the others in order`() {
        val rows =
            packageRows(
                listOf(UserPackage(island, "com.a"), UserPackage(owner, "com.a"), UserPackage(work, "com.a")),
                self = owner,
            )
        assertEquals(listOf(PackageRow(UserPackage(owner, "com.a"), listOf(work, island))), rows)
    }

    @Test
    fun `a package only in other users is shown through its lowest user, and names every one of them`() {
        val rows = packageRows(listOf(UserPackage(island, "com.b"), UserPackage(work, "com.b")), self = owner)
        assertEquals(listOf(PackageRow(UserPackage(work, "com.b"), listOf(work, island))), rows)
    }

    @Test
    fun `each package gets its own row`() {
        val rows =
            packageRows(
                listOf(UserPackage(owner, "com.a"), UserPackage(owner, "com.b"), UserPackage(island, "com.b")),
                self = owner,
            )
        assertEquals(
            listOf(
                PackageRow(UserPackage(owner, "com.a"), emptyList()),
                PackageRow(UserPackage(owner, "com.b"), listOf(island)),
            ),
            rows,
        )
    }
}

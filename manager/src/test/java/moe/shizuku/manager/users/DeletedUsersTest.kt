package moe.shizuku.manager.users

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import rikka.shizuku.server.UserKind

/**
 * Records of a user are forgotten only once the device confirms the user is gone: a profile restored from a backup on
 * another phone, or one that could not be read this time, keeps its records.
 */
class DeletedUsersTest {

    private val owner = UserId(0)
    private val work = UserId(10)
    private val island = UserId(13)

    private val exists: Result<AppUser?> =
        Result.success(AppUser(work, "Work", UserKind.WORK_PROFILE, UserState.RUNNING))
    private val gone: Result<AppUser?> = Result.success(null)
    private val failed: Result<AppUser?> = Result.failure(IllegalStateException("no shell"))

    private fun lookups(
        vararg answers: Pair<UserId, Result<AppUser?>>
    ): Pair<MutableList<UserId>, (UserId) -> Result<AppUser?>> {
        val asked = mutableListOf<UserId>()
        val byUser = answers.toMap()
        return asked to
            { user: UserId ->
                asked += user
                byUser.getValue(user)
            }
    }

    @Test
    fun `a user confirmed gone has its records pruned`() {
        val (_, lookup) = lookups(island to gone)
        val records = setOf(UserPackage(owner, "com.a"), UserPackage(island, "com.bank"))

        assertEquals(setOf(island), deletedUsers(records.users(), listed = setOf(owner), self = owner, lookup))
        assertEquals(setOf(UserPackage(owner, "com.a")), records.withoutUsers(setOf(island)))
    }

    @Test
    fun `a user missing from the list but whose lookup failed keeps its records`() {
        val (_, lookup) = lookups(island to failed)

        assertTrue(deletedUsers(setOf(island), listed = setOf(owner), self = owner, lookup).isEmpty())
    }

    @Test
    fun `a user missing from the list that the lookup still finds keeps its records`() {
        val (_, lookup) = lookups(work to exists)

        assertTrue(deletedUsers(setOf(work), listed = setOf(owner), self = owner, lookup).isEmpty())
    }

    @Test
    fun `listed users and this user are never looked up, so one user costs nothing`() {
        val (asked, lookup) = lookups()

        assertTrue(deletedUsers(setOf(owner, work), listed = setOf(work), self = owner, lookup).isEmpty())
        assertTrue(deletedUsers(setOf(owner), listed = emptySet(), self = owner, lookup).isEmpty())
        assertEquals(emptyList<UserId>(), asked)
    }
}

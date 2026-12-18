package moe.shizuku.manager.users

import org.junit.Assert.assertEquals
import org.junit.Test
import rikka.shizuku.server.UserKind

/** The user chips come from the device's users, so a user with no rows, or whose listing failed, still has one. */
class ChipUsersTest {

    private val owner = AppUser(UserId(0), "Owner", UserKind.MAIN, UserState.RUNNING)
    private val island = AppUser(UserId(13), "Island", UserKind.WORK_PROFILE, UserState.PAUSED)

    @Test
    fun `every user on the device gets a chip, rows or not, in id order`() {
        val known = mapOf(island.id to island, owner.id to owner)

        assertEquals(listOf(owner, island), chipUsers(known, rowUsers = setOf(owner.id)))
    }

    @Test
    fun `a user a row names that the device list lacks still gets a chip`() {
        val known = mapOf(owner.id to owner)

        assertEquals(listOf(owner, unreadUser(UserId(10))), chipUsers(known, rowUsers = setOf(UserId(10))))
    }
}

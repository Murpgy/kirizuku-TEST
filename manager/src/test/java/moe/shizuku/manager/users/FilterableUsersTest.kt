package moe.shizuku.manager.users

import org.junit.Assert.assertEquals
import org.junit.Test
import rikka.shizuku.server.UserKind

/** A list's users come from the device's, so a user with no rows, or whose listing failed, can still be chosen. */
class FilterableUsersTest {

    private val owner = AppUser(UserId(0), "Owner", UserKind.MAIN, UserState.RUNNING)
    private val island = AppUser(UserId(13), "Island", UserKind.WORK_PROFILE, UserState.PAUSED)

    @Test
    fun `every user on the device is offered, rows or not, in id order`() {
        val known = mapOf(island.id to island, owner.id to owner)

        assertEquals(listOf(owner, island), filterableUsers(known, rowUsers = setOf(owner.id)))
    }

    @Test
    fun `a user a row names that the device list lacks is still offered`() {
        val known = mapOf(owner.id to owner)

        assertEquals(listOf(owner, unreadUser(UserId(10))), filterableUsers(known, rowUsers = setOf(UserId(10))))
    }
}

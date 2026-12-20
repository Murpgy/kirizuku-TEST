package moe.shizuku.manager.toolbox.install

import moe.shizuku.manager.users.AppUser
import moe.shizuku.manager.users.UserId
import moe.shizuku.manager.users.UserState
import org.junit.Assert.assertEquals
import org.junit.Test
import rikka.shizuku.server.UserKind

class InstallUsersTest {

    @Test
    fun `install for lists this user, each other user and profile, then all users`() {
        val choices =
            installUserChoices(
                users =
                    listOf(
                        AppUser(UserId(0), "Owner", UserKind.MAIN, UserState.RUNNING),
                        AppUser(UserId(10), "Work", UserKind.WORK_PROFILE, UserState.RUNNING),
                        AppUser(UserId(11), "Island", UserKind.WORK_PROFILE, UserState.PAUSED),
                    ),
                self = UserId(0),
            )

        assertEquals(listOf("current", "10", "11", "all"), choices.map { it.value })
        assertEquals(listOf(null, "Work", "Island", null), choices.map { it.user?.name })
    }

    @Test
    fun `a device with one user still offers this user and all users`() {
        val choices =
            installUserChoices(
                users = listOf(AppUser(UserId(0), "Owner", UserKind.MAIN, UserState.RUNNING)),
                self = UserId(0),
            )

        assertEquals(listOf("current", "all"), choices.map { it.value })
    }
}

package moe.shizuku.manager.users

import org.junit.Assert.assertEquals
import org.junit.Test
import rikka.shizuku.server.UserKind

class UsersTest {

    private val quietMode = 0x80
    private val managedProfile = 0x20

    @Test
    fun `a user is read with its kind and name`() {
        assertEquals(
            AppUser(UserId(10), "Work", UserKind.WORK_PROFILE, UserState.RUNNING),
            appUser(10, "Work", "android.os.usertype.profile.MANAGED", managedProfile, "RUNNING_UNLOCKED"),
        )
    }

    @Test
    fun `a profile with its apps switched off is paused, whatever its started state`() {
        assertEquals(UserState.PAUSED, appUser(10, "Work", null, managedProfile or quietMode, "RUNNING_LOCKED").state)
    }

    @Test
    fun `a user the system has not started, or is stopping, is stopped`() {
        assertEquals(UserState.STOPPED, appUser(11, "Guest", null, 0, "User is not started: 11").state)
        assertEquals(UserState.STOPPED, appUser(11, "Guest", null, 0, "STOPPING").state)
        assertEquals(UserState.STOPPED, appUser(11, "Guest", null, 0, "SHUTDOWN").state)
    }

    @Test
    fun `a locked or booting user still counts as running`() {
        assertEquals(UserState.RUNNING, appUser(11, "Guest", null, 0, "RUNNING_LOCKED").state)
        assertEquals(UserState.RUNNING, appUser(11, "Guest", null, 0, "BOOTING").state)
    }

    @Test
    fun `an unreadable started state is taken as running, so nothing is refused for a read that failed`() {
        assertEquals(UserState.RUNNING, appUser(11, "Guest", null, 0, startedState = null).state)
    }

    @Test
    fun `a blank name is no name`() {
        assertEquals(null, appUser(13, " ", null, 0, "RUNNING_UNLOCKED").name)
    }

    @Test
    fun `without a readable user list, the user running kirizuku is the only one`() {
        assertEquals(
            listOf(AppUser(UserId(0), null, UserKind.MAIN, UserState.RUNNING)),
            usersOrSelf(read = null, self = UserId(0)),
        )
        assertEquals(
            listOf(AppUser(UserId(0), null, UserKind.MAIN, UserState.RUNNING)),
            usersOrSelf(read = emptyList(), self = UserId(0)),
        )
    }
}

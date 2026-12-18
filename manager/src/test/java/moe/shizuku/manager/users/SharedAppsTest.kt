package moe.shizuku.manager.users

import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import org.junit.Assert.assertEquals
import org.junit.Test

/** Pickers that want one entry per package (the log's app picker, shell suggestions) keep work-only apps. */
class SharedAppsTest {

    private fun copy(packageName: String, user: Int): PackageInfo =
        PackageInfo().also { info ->
            info.packageName = packageName
            info.applicationInfo = ApplicationInfo().also { it.uid = user * 100_000 + 10_123 }
        }

    @Test
    fun `a package in two users is listed once, as this user's copy`() {
        val main = copy("com.bank", 0)
        val work = copy("com.bank", 13)

        assertEquals(listOf(main), sharedApps(listOf(work, main), self = UserId(0)).map { it.info })
    }

    @Test
    fun `a package only in another user is still listed`() {
        val workOnly = copy("com.island", 13)

        assertEquals(
            listOf(SharedApp(workOnly, listOf(UserId(13)))),
            sharedApps(listOf(copy("com.a", 0), workOnly), self = UserId(0)).drop(1),
        )
    }
}

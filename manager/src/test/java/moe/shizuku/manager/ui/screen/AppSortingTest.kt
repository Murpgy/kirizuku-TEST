package moe.shizuku.manager.ui.screen

import android.content.pm.PackageInfo
import org.junit.Assert.assertEquals
import org.junit.Test

/** Sorting keeps an app's copies side by side, at the first copy's place, whatever the order sorts by. */
class AppSortingTest {

    private fun copy(packageName: String, installed: Long): PackageInfo =
        PackageInfo().also {
            it.packageName = packageName
            it.firstInstallTime = installed
        }

    @Test
    fun `copies of one package end up next to each other at the first copy's place`() {
        val ordered = listOf("a@0", "b@0", "a@13", "c@0", "b@13").withCopiesTogether { it.substringBefore('@') }

        assertEquals(listOf("a@0", "a@13", "b@0", "b@13", "c@0"), ordered)
    }

    @Test
    fun `sorting by install date keeps a work copy installed much later next to the main copy`() {
        val main = copy("com.bank", installed = 300)
        val shop = copy("com.shop", installed = 200)
        val work = copy("com.bank", installed = 100)

        val ordered = listOf(work, shop, main).sortedForDisplay(RECENTLY_INSTALLED) { it.packageName }

        assertEquals(listOf(main, work, shop), ordered)
    }
}

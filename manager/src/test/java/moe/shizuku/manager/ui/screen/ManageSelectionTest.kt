package moe.shizuku.manager.ui.screen

import moe.shizuku.manager.users.UserId
import moe.shizuku.manager.users.UserPackage
import org.junit.Assert.assertEquals
import org.junit.Test

/** A bulk change acts on what the list shows: a copy selected and then filtered away is left alone. */
class ManageSelectionTest {

    private val mainBank = UserPackage(UserId(0), "com.bank")
    private val workBank = UserPackage(UserId(13), "com.bank")
    private val workShop = UserPackage(UserId(13), "com.shop")

    @Test
    fun `filtered to Island, only Island's selected copies are changed`() {
        val targets =
            bulkTargets(
                shown = listOf(workBank, workShop),
                selected = setOf(mainBank, workBank),
                pinned = emptySet(),
            )
        assertEquals(listOf(workBank), targets)
    }

    @Test
    fun `a pinned copy is never changed, though its other copy is`() {
        val targets =
            bulkTargets(
                shown = listOf(mainBank, workBank),
                selected = setOf(mainBank, workBank),
                pinned = setOf(mainBank),
            )
        assertEquals(listOf(workBank), targets)
    }
}

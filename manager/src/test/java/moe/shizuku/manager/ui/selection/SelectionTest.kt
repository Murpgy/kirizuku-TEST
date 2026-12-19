package moe.shizuku.manager.ui.selection

import moe.shizuku.manager.users.UserId
import moe.shizuku.manager.users.UserPackage
import org.junit.Assert.assertEquals
import org.junit.Test

/** A bulk change acts on what the list shows: a row selected and then filtered away, or pinned, is left alone. */
class SelectionTest {

    private val mainBank = UserPackage(UserId(0), "com.bank")
    private val workBank = UserPackage(UserId(13), "com.bank")
    private val workShop = UserPackage(UserId(13), "com.shop")

    @Test
    fun `filtered to Island, only Island's selected copies are changed`() {
        val selection = Selection.On(setOf(mainBank, workBank))

        assertEquals(listOf(workBank), selection.targets(shown = listOf(workBank, workShop)))
    }

    @Test
    fun `a pinned copy is never changed, though its other copy is`() {
        val selection = Selection.On(setOf(mainBank, workBank))

        assertEquals(listOf(workBank), selection.targets(shown = listOf(mainBank, workBank), pinned = setOf(mainBank)))
    }

    @Test
    fun `targets keep the list's order`() {
        val selection = Selection.On(setOf(workShop, mainBank))

        assertEquals(listOf(mainBank, workShop), selection.targets(shown = listOf(mainBank, workBank, workShop)))
    }

    @Test
    fun `nothing selected changes nothing`() {
        assertEquals(emptyList<UserPackage>(), Selection.Off.targets(shown = listOf(mainBank)))
    }

    @Test
    fun `select all is what is shown`() {
        assertEquals(
            Selection.On(setOf(mainBank, workShop)),
            Selection.Off.withAllShown(listOf(mainBank, workShop)),
        )
    }

    @Test
    fun `select all keeps rows selected outside what is shown, and a second press clears only what is shown`() {
        val selection = Selection.On(setOf(workBank)).withAllShown(listOf(mainBank, workShop))

        assertEquals(Selection.On(setOf(workBank, mainBank, workShop)), selection)
        assertEquals(Selection.On(setOf(workBank)), selection.withAllShown(listOf(mainBank, workShop)))
    }

    @Test
    fun `a long press starts selecting at that row, and unticking the last row ends it`() {
        val started = Selection.Off.toggled(mainBank)

        assertEquals(Selection.On(setOf(mainBank)), started)
        assertEquals(Selection.Off, started.toggled(mainBank))
    }

    @Test
    fun `rows that are gone leave the selection`() {
        assertEquals(Selection.On(setOf(mainBank)), Selection.On(setOf(mainBank, workBank)).within(setOf(mainBank)))
        assertEquals(Selection.Off, Selection.On(setOf(workBank)).within(setOf(mainBank)))
    }
}

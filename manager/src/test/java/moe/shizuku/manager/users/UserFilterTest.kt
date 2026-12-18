package moe.shizuku.manager.users

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UserFilterTest {

    private val owner = UserId(0)
    private val island = UserId(13)

    @Test
    fun `a remembered filter reads back as it was saved`() {
        assertEquals(UserFilter.All, UserFilter.parse(UserFilter.All.stored()))
        assertEquals(UserFilter.Only(island), UserFilter.parse(UserFilter.Only(island).stored()))
    }

    @Test
    fun `nothing remembered, or something unreadable, shows every user`() {
        assertEquals(UserFilter.All, UserFilter.parse(null))
        assertEquals(UserFilter.All, UserFilter.parse("work"))
    }

    @Test
    fun `a remembered user who is gone falls back to every user, so apps never look missing`() {
        assertEquals(UserFilter.All, UserFilter.Only(island).within(setOf(owner)))
        assertEquals(UserFilter.Only(island), UserFilter.Only(island).within(setOf(owner, island)))
    }

    @Test
    fun `a filter admits only its user's copies`() {
        assertTrue(UserFilter.All.admits(island))
        assertTrue(UserFilter.Only(island).admits(island))
        assertFalse(UserFilter.Only(island).admits(owner))
    }
}

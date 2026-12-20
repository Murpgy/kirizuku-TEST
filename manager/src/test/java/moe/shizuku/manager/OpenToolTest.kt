package moe.shizuku.manager

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OpenToolTest {

    @Test
    fun `a named shell route opens the shell`() {
        assertEquals("shell", openToolRoute("shell"))
    }

    @Test
    fun `a missing or blank tool route opens nothing extra`() {
        assertNull(openToolRoute(null))
        assertNull(openToolRoute(""))
        assertNull(openToolRoute(" "))
    }
}

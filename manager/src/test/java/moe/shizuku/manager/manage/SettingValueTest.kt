package moe.shizuku.manager.manage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingValueTest {

    private val services = ReadBack.COMPONENT_LIST

    @Test
    fun `the accessibility service list is read back as components`() {
        val key = Signal.ACCESSIBILITY.keys.single { it.name == "enabled_accessibility_services" }
        assertEquals(ReadBack.COMPONENT_LIST, key.readBack)
    }

    @Test
    fun `accessibility services kept in another order or with short class names are the same list`() {
        assertTrue(
            sameSettingValue(
                services,
                read = "com.b/.B:com.a/com.a.A",
                written = "com.a/.A:com.b/com.b.B",
            )
        )
    }

    @Test
    fun `an accessibility service the platform dropped is a different list`() {
        assertFalse(sameSettingValue(services, read = "com.a/.A", written = "com.a/.A:com.b/.B"))
    }

    @Test
    fun `no accessibility services read as unset or empty are the same`() {
        assertTrue(sameSettingValue(services, read = null, written = ""))
    }

    @Test
    fun `any other setting must read back exactly`() {
        assertTrue(sameSettingValue(ReadBack.EXACT, read = "1", written = "1"))
        assertFalse(sameSettingValue(ReadBack.EXACT, read = "1", written = "01"))
        assertFalse(sameSettingValue(ReadBack.EXACT, read = null, written = ""))
    }
}

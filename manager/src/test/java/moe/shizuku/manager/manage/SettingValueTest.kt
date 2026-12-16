package moe.shizuku.manager.manage

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingValueTest {

    private val services = "enabled_accessibility_services"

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
        assertTrue(sameSettingValue("adb_enabled", read = "1", written = "1"))
        assertFalse(sameSettingValue("adb_enabled", read = "1", written = "01"))
        assertFalse(sameSettingValue("adb_enabled", read = null, written = ""))
    }
}

package moe.shizuku.manager.ui.screen

import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import moe.shizuku.manager.ui.filter.FilterFields
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** An app's kinds are a set, and a list with a Kind field starts with System apps out of the way. */
class AppKindTest {

    private fun app(name: String, flags: Int = 0, enabled: Boolean = true, installed: Boolean = true) =
        PackageInfo().apply {
            packageName = name
            applicationInfo =
                if (installed) {
                    ApplicationInfo().apply {
                        this.flags = flags
                        this.enabled = enabled
                    }
                } else {
                    null
                }
        }

    private val fields = FilterFields(listOf(kindField(launcherless = setOf("com.hidden"))))

    @Test
    fun `a disabled system app with no launcher entry is all three`() {
        val app = app("com.hidden", flags = ApplicationInfo.FLAG_SYSTEM, enabled = false)

        assertEquals(setOf(AppKind.SYSTEM, AppKind.DISABLED, AppKind.HIDDEN), app.kinds(setOf("com.hidden")))
    }

    @Test
    fun `an uninstalled app is neither user nor system`() {
        assertEquals(emptySet<AppKind>(), app("com.gone", installed = false).kinds(emptySet()))
    }

    @Test
    fun `the default hides system apps and keeps the rest`() {
        assertFalse(KIND_DEFAULT.matches(app("android", flags = ApplicationInfo.FLAG_SYSTEM), fields))
        assertTrue(KIND_DEFAULT.matches(app("com.bank"), fields))
        assertTrue(KIND_DEFAULT.matches(app("com.gone", installed = false), fields))
    }

    @Test
    fun `the default survives being read back against the field`() {
        assertEquals(KIND_DEFAULT, KIND_DEFAULT.within(fields))
    }
}

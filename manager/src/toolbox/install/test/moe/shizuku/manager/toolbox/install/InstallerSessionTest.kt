package moe.shizuku.manager.toolbox.install

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InstallerSessionTest {

    @Test
    fun `a session starts from the saved options with replace on until anything is saved`() {
        val store = MemoryOptionsStore()
        val session = InstallerSession(store)

        assertTrue(session.options.replace)
        assertFalse(session.options.downgrade)
        assertFalse(session.options.grantAll)
        assertEquals("current", session.options.user)
        assertEquals(0, session.options.location)
        assertNull(session.options.dexoptFilter)
        assertNull(session.options.installerPackage)
        assertNull(session.options.referrer)
    }

    @Test
    fun `changing an option writes it immediately`() {
        val store = MemoryOptionsStore()
        val session = InstallerSession(store)

        session.changeOptions(session.options.copy(replace = false, grantAll = true, user = "all"))

        assertFalse(store.saved.replace)
        assertTrue(store.saved.grantAll)
        assertEquals("all", store.saved.user)
        assertFalse(session.options.replace)
        assertTrue(session.options.grantAll)
    }

    @Test
    fun `the next session restores the saved switches, user, location, dexopt, and spoofed source`() {
        val store = MemoryOptionsStore()
        val first = InstallerSession(store)
        first.changeOptions(
            first.options.copy(
                replace = false,
                downgrade = true,
                grantAll = true,
                allowTest = true,
                keepRunning = true,
                skipVerification = true,
                bypassLowTargetSdk = true,
                instant = true,
                rollback = true,
                ignoreDexoptProfile = true,
                user = "all",
                location = 2,
                dexoptFilter = "speed",
                installerPackage = "com.android.vending",
            )
        )

        val next = InstallerSession(store)

        assertFalse(next.options.replace)
        assertTrue(next.options.downgrade)
        assertTrue(next.options.grantAll)
        assertTrue(next.options.allowTest)
        assertTrue(next.options.keepRunning)
        assertTrue(next.options.skipVerification)
        assertTrue(next.options.bypassLowTargetSdk)
        assertTrue(next.options.instant)
        assertTrue(next.options.rollback)
        assertTrue(next.options.ignoreDexoptProfile)
        assertEquals("all", next.options.user)
        assertEquals(2, next.options.location)
        assertEquals("speed", next.options.dexoptFilter)
        assertEquals("com.android.vending", next.options.installerPackage)
    }

    @Test
    fun `the referrer is used for this visit and is empty on the next session`() {
        val store = MemoryOptionsStore()
        val first = InstallerSession(store)
        first.changeOptions(first.options.copy(referrer = "https://example.test/from"))

        assertEquals("https://example.test/from", first.options.referrer)
        assertNull(store.saved.referrer)

        val next = InstallerSession(store)
        assertNull(next.options.referrer)
    }
}

private class MemoryOptionsStore : InstallerOptionsStore {
    var saved: AppInstall.Options = AppInstall.Options()

    override fun load(): AppInstall.Options = saved

    override fun save(options: AppInstall.Options) {
        saved = options.copy(referrer = null)
    }
}

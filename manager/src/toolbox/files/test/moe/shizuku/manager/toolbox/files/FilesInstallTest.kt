package moe.shizuku.manager.toolbox.files

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FilesInstallTest {

    @Test
    fun `a selection of only packages offers Install`() {
        assertTrue(offersInstall(listOf(file("one.apk"), file("two.apks"))))
        assertTrue(offersInstall(listOf(file("app.xapk"))))
    }

    @Test
    fun `a mixed selection does not offer Install`() {
        assertFalse(offersInstall(listOf(file("one.apk"), file("notes.txt"))))
        assertFalse(offersInstall(listOf(folder("Download"))))
        assertFalse(offersInstall(emptyList()))
    }
}

private fun file(name: String) = FilesPick(name = name, directory = false)

private fun folder(name: String) = FilesPick(name = name, directory = true)

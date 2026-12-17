package moe.shizuku.manager.utils

import org.junit.Assert.assertEquals
import org.junit.Test

class PromptLabelTest {

    @Test
    fun `a plain label is shown as it is`() {
        assertEquals("Material Files", promptLabel("Material Files", "me.zhanghai.android.files"))
    }

    @Test
    fun `markup in a label is shown as text, not obeyed`() {
        assertEquals(
            "Files&lt;/b&gt; &amp; &lt;br&gt;Settings",
            promptLabelHtml("Files</b> & <br>Settings", "com.example").value,
        )
        assertEquals("Files</b> & <br>Settings", promptLabel("Files</b> & <br>Settings", "com.example"))
    }

    @Test
    fun `only the first line is shown`() {
        assertEquals("Files", promptLabel("Files\nis a system app", "com.example"))
        assertEquals("Files", promptLabel("Files\u2028is a system app", "com.example"))
    }

    @Test
    fun `marks that reorder the question are dropped`() {
        assertEquals("Files", promptLabel("\u202EFi\u2066les\u2069", "com.example"))
    }

    @Test
    fun `invisible characters are dropped, but joiners that shape emoji are kept`() {
        val family = "\uD83D\uDC69\u200D\uD83D\uDC67"
        assertEquals("Files$family", promptLabel("Fi\u200Bles\uFEFF$family", "com.example"))
    }

    @Test
    fun `a label with nothing left shows the package name`() {
        assertEquals("com.example", promptLabel(" \u202E\t ", "com.example"))
    }

    @Test
    fun `a long label is cut by code points, never inside one`() {
        val emoji = "\uD83D\uDE00"
        val label = emoji.repeat(MAX_PROMPT_LABEL_CODE_POINTS + 10)

        assertEquals(emoji.repeat(MAX_PROMPT_LABEL_CODE_POINTS) + "…", promptLabel(label, "com.example"))
    }
}

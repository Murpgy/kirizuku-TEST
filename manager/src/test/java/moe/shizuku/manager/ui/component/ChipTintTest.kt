package moe.shizuku.manager.ui.component

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

/** The fact chips (System, User, Hidden) stay readable on the theme they are drawn in (WCAG AA for small text). */
class ChipTintTest {

    private val lightBackgrounds = listOf(Color.White, Color(0xFFF3EDF7))
    private val darkBackgrounds = listOf(Color.Black, Color(0xFF2B2930))

    private fun contrast(a: Color, b: Color): Float {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05f) / (lo + 0.05f)
    }

    private fun assertReadable(dark: Boolean, backgrounds: List<Color>) {
        FactChip.entries.forEach { chip ->
            val tint = factTint(chip, dark)
            backgrounds.forEach { background ->
                val ratio = contrast(tint.label, tint.surface.compositeOver(background))
                assertTrue("$chip on $background (dark=$dark): $ratio", ratio >= 4.5f)
            }
        }
    }

    @Test fun `fact chips are readable on a light theme`() = assertReadable(dark = false, lightBackgrounds)

    @Test fun `fact chips are readable on a dark theme`() = assertReadable(dark = true, darkBackgrounds)
}

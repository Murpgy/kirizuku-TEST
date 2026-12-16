package moe.shizuku.manager.authorization

/** Past this the label is cut: long enough for real app names, short enough not to push the question off the dialog. */
internal const val MAX_PROMPT_LABEL_CODE_POINTS = 50

private const val ELLIPSIS = "…"

private val LINE_BREAKS = charArrayOf('\n', '\r', '\u0085', '\u2028', '\u2029')

/** Joiners shape emoji sequences and Indic scripts; every other format character only hides or reorders text. */
private val KEPT_FORMAT_CHARACTERS = setOf(0x200C, 0x200D)

/**
 * Another app's label as the permission prompt's HTML can hold it: its first line, without control or format
 * characters (bidi marks among them), cut to [MAX_PROMPT_LABEL_CODE_POINTS], and escaped; [packageName] when nothing
 * is left.
 */
internal fun promptLabelHtml(label: CharSequence, packageName: String): String {
    val firstLine = label.toString().substringBefore(LINE_BREAKS)
    val visible = firstLine.codePoints().filter(::isShown).toArray()
    val shown = String(visible, 0, visible.size).trim().ifEmpty { packageName }
    val cut = shown.codePointCount(0, shown.length) > MAX_PROMPT_LABEL_CODE_POINTS
    val kept = if (cut) shown.take(shown.offsetByCodePoints(0, MAX_PROMPT_LABEL_CODE_POINTS)) + ELLIPSIS else shown
    return escapeHtml(kept)
}

private fun isShown(codePoint: Int): Boolean =
    !Character.isISOControl(codePoint) &&
        (Character.getType(codePoint) != Character.FORMAT.toInt() || codePoint in KEPT_FORMAT_CHARACTERS)

private fun String.substringBefore(delimiters: CharArray): String =
    indexOfAny(delimiters).let { if (it < 0) this else substring(0, it) }

private fun escapeHtml(text: String): String = buildString {
    text.forEach { c ->
        append(
            when (c) {
                '&' -> "&amp;"
                '<' -> "&lt;"
                '>' -> "&gt;"
                '"' -> "&quot;"
                '\'' -> "&#39;"
                else -> c
            }
        )
    }
}

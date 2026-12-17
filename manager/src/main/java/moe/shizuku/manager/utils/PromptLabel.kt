package moe.shizuku.manager.utils

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager

/** Past this the label is cut: long enough for real app names, short enough not to push the question off the dialog. */
internal const val MAX_PROMPT_LABEL_CODE_POINTS = 50

private const val ELLIPSIS = "…"

private val LINE_BREAKS = charArrayOf('\n', '\r', '\u0085', '\u2028', '\u2029')

/** Joiners shape emoji sequences and Indic scripts; every other format character only hides or reorders text. */
private val KEPT_FORMAT_CHARACTERS = setOf(0x200C, 0x200D)

/** Text already escaped for an HTML template; only [promptLabelHtml] makes one. */
@JvmInline
value class PromptHtml private constructor(val value: String) {
    internal companion object {
        fun escaping(text: String): PromptHtml = PromptHtml(escapeHtml(text))
    }
}

/**
 * Another app's label as a prompt shows it: its first line, without control or format characters (bidi marks among
 * them), cut to [MAX_PROMPT_LABEL_CODE_POINTS]; [packageName] when nothing is left.
 */
internal fun promptLabel(label: CharSequence, packageName: String): String {
    val firstLine = label.toString().substringBefore(LINE_BREAKS)
    val visible = firstLine.codePoints().filter(::isShown).toArray()
    val shown = String(visible, 0, visible.size).trim().ifEmpty { packageName }
    val cut = shown.codePointCount(0, shown.length) > MAX_PROMPT_LABEL_CODE_POINTS
    return if (cut) shown.take(shown.offsetByCodePoints(0, MAX_PROMPT_LABEL_CODE_POINTS)) + ELLIPSIS else shown
}

internal fun promptLabelHtml(label: CharSequence, packageName: String): PromptHtml =
    PromptHtml.escaping(promptLabel(label, packageName))

/** Reads another app's resources, which a broken APK can fail in any way; its package name will do. */
@Suppress("TooGenericExceptionCaught", "SwallowedException")
internal fun ApplicationInfo.labelOrPackage(pm: PackageManager): CharSequence =
    try {
        loadLabel(pm)
    } catch (e: Exception) {
        packageName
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

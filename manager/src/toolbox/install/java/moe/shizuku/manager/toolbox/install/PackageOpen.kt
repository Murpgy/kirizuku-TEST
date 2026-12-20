package moe.shizuku.manager.toolbox.install

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.IntentCompat
import java.io.File

internal const val PACKAGE_MIME = "application/vnd.android.package-archive"
internal const val GENERIC_MIME = "application/octet-stream"

/** Deprecated in the SDK, still sent by file managers that open an APK as an install. */
internal const val ACTION_INSTALL_PACKAGE = "android.intent.action.INSTALL_PACKAGE"

private val PACKAGE_ACTIONS =
    setOf(Intent.ACTION_VIEW, Intent.ACTION_SEND, Intent.ACTION_SEND_MULTIPLE, ACTION_INSTALL_PACKAGE)

private val PACKAGE_EXTENSIONS = setOf("apk", "apks", "apkm", "xapk")

/** Whether this open is a package Kirizuku should take: action, MIME, and display name in. */
fun acceptsPackageOpen(action: String?, mime: String?, name: String?): Boolean {
    if (action !in PACKAGE_ACTIONS) return false
    if (mime == PACKAGE_MIME) return true
    if (mime != GENERIC_MIME) return false
    val extension = name?.substringAfterLast('.', missingDelimiterValue = "")?.lowercase().orEmpty()
    return extension in PACKAGE_EXTENSIONS
}

internal data class IncomingPackages(val paths: List<String>, val unread: List<String>)

/** Copies accepted content URIs into the app cache so details can be read while Shizuku is stopped. */
internal fun receivePackages(context: Context, intent: Intent): IncomingPackages {
    val mime = intent.type
    val paths = ArrayList<String>()
    val unread = ArrayList<String>()
    for (uri in packageUris(intent)) {
        val name = displayName(context, uri) ?: uri.lastPathSegment ?: "package.apk"
        if (!acceptsPackageOpen(intent.action, mime ?: context.contentResolver.getType(uri), name)) {
            continue
        }
        val copied = copyToCache(context, uri, name)
        if (copied == null) unread += name else paths += copied
    }
    return IncomingPackages(paths, unread)
}

internal fun packageUris(intent: Intent): List<Uri> =
    when (intent.action) {
        Intent.ACTION_VIEW,
        ACTION_INSTALL_PACKAGE -> listOfNotNull(intent.data)
        Intent.ACTION_SEND ->
            listOfNotNull(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java))
        Intent.ACTION_SEND_MULTIPLE ->
            IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
        else -> emptyList()
    }

internal fun intentAccepted(context: Context, intent: Intent): Boolean {
    val uris = packageUris(intent)
    if (uris.isEmpty()) return false
    return uris.any { uri ->
        val name = displayName(context, uri) ?: uri.lastPathSegment
        acceptsPackageOpen(intent.action, intent.type ?: context.contentResolver.getType(uri), name)
    }
}

private fun copyToCache(context: Context, uri: Uri, name: String): String? =
    runCatching {
            val safe = name.substringAfterLast('/').ifBlank { "package.apk" }
            val dir = File(context.cacheDir, "open-${System.nanoTime()}").apply { mkdirs() }
            val target = File(dir, safe)
            context.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            } ?: return null
            target.absolutePath
        }
        .getOrNull()

private fun displayName(context: Context, uri: Uri): String? =
    runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                val column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (column >= 0 && cursor.moveToFirst()) cursor.getString(column) else null
            }
        }
        .getOrNull()

package moe.shizuku.manager.toolbox.mergesplits

import android.content.Context
import android.os.Build
import android.util.DisplayMetrics
import com.reandroid.apk.ApkBundle
import com.reandroid.arsc.chunk.xml.AndroidManifestBlock
import java.io.File
import java.io.IOException
import java.util.zip.ZipFile
import moe.shizuku.manager.utils.ApkSigner

enum class MergeMode {
    DeviceOnly,
    Universal,
}

enum class MergeStage {
    Extracting,
    Merging,
    Signing,
}

data class DeviceProfile(
    /** Ordered from highest to lowest preference, matching [Build.SUPPORTED_ABIS]. */
    val abis: List<String>,
    val densityBucket: String,
    val languages: Set<String>,
) {
    companion object {
        fun current(context: Context): DeviceProfile {
            val abis = Build.SUPPORTED_ABIS.map { it.replace('-', '_').lowercase() }
            val densityBucket = densityBucketFor(context.resources.displayMetrics.densityDpi)
            val locales = context.resources.configuration.locales
            val languages = buildSet {
                for (i in 0 until locales.size()) {
                    val lang = locales.get(i).language.lowercase()
                    if (lang.isNotEmpty()) add(lang)
                }
            }
            return DeviceProfile(abis = abis, densityBucket = densityBucket, languages = languages)
        }

        internal fun densityBucketFor(dpi: Int): String =
            when {
                dpi <= DisplayMetrics.DENSITY_LOW -> "ldpi"
                dpi <= DisplayMetrics.DENSITY_MEDIUM -> "mdpi"
                dpi <= DisplayMetrics.DENSITY_TV -> "tvdpi"
                dpi <= DisplayMetrics.DENSITY_HIGH -> "hdpi"
                dpi <= DisplayMetrics.DENSITY_XHIGH -> "xhdpi"
                dpi <= DisplayMetrics.DENSITY_XXHIGH -> "xxhdpi"
                else -> "xxxhdpi"
            }
    }
}

data class SplitEntry(
    val name: String,
    val sizeBytes: Long,
    val isBase: Boolean,
    val matchesDevice: Boolean,
)

object SplitMerger {
    private val KNOWN_ABIS = setOf("armeabi", "armeabi_v7a", "arm64_v8a", "x86", "x86_64", "mips", "mips64")
    private val KNOWN_DENSITIES = setOf("ldpi", "mdpi", "tvdpi", "hdpi", "xhdpi", "xxhdpi", "xxxhdpi", "nodpi")
    private val SPLIT_METADATA_NAMES =
        setOf(
            "com.android.vending.splits",
            "com.android.vending.splits.required",
            "com.android.vending.derived.apk.id",
        )
    private val LANG_TOKEN = Regex("^[a-z]{2}(_r[a-z]{2})?$")

    fun isSplitArchive(name: String): Boolean {
        val lower = name.lowercase()
        return lower.endsWith(".apks") || lower.endsWith(".apkm") || lower.endsWith(".xapk")
    }

    fun inspectSplits(archive: File, device: DeviceProfile): List<SplitEntry> {
        ZipFile(archive).use { zip ->
            val raw =
                zip.entries()
                    .asSequence()
                    .filter { !it.isDirectory && it.name.lowercase().endsWith(".apk") }
                    .map { it.name to it.size.coerceAtLeast(0L) }
                    .toList()
            val presentAbis = raw.mapNotNullTo(HashSet()) { (name, _) -> abiQualifier(name) }
            val preferredAbi = device.abis.firstOrNull { it in presentAbis }
            val effectiveDevice = if (preferredAbi != null) device.copy(abis = listOf(preferredAbi)) else device
            val entries = raw.map { (name, size) ->
                val baseName = name.substringAfterLast('/')
                val isBase = isBaseApk(baseName)
                SplitEntry(
                    name = name,
                    sizeBytes = size,
                    isBase = isBase,
                    matchesDevice = isBase || matchesDevice(baseName, effectiveDevice),
                )
            }
            return entries.sortedWith(compareByDescending<SplitEntry> { it.isBase }.thenBy { it.name.lowercase() })
        }
    }

    private fun abiQualifier(fileName: String): String? {
        val stem = fileName.substringAfterLast('/').removeSuffix(".apk").lowercase()
        val qualifier =
            when {
                stem.startsWith("split_config.") -> stem.removePrefix("split_config.")
                stem.startsWith("config.") -> stem.removePrefix("config.")
                else -> return null
            }
        val normalized = qualifier.replace('-', '_')
        return normalized.takeIf { it in KNOWN_ABIS }
    }

    fun defaultSelection(splits: List<SplitEntry>, mode: MergeMode): Set<String> =
        when (mode) {
            MergeMode.Universal -> splits.mapTo(linkedSetOf()) { it.name }
            MergeMode.DeviceOnly -> splits.filter { it.isBase || it.matchesDevice }.mapTo(linkedSetOf()) { it.name }
        }

    internal fun isBaseApk(fileName: String): Boolean {
        val lower = fileName.lowercase()
        return lower == "base.apk" || lower == "base-master.apk"
    }

    /** Matches config split names (`split_config.arm64_v8a.apk`, `split_config.xhdpi.apk`, `split_config.en.apk`). */
    internal fun matchesDevice(fileName: String, device: DeviceProfile): Boolean {
        val stem = fileName.substringAfterLast('/').removeSuffix(".apk").lowercase()
        val qualifier =
            when {
                stem.startsWith("split_config.") -> stem.removePrefix("split_config.")
                stem.startsWith("config.") -> stem.removePrefix("config.")
                else -> null
            }
        val normalized = qualifier?.replace('-', '_')
        return when {
            normalized == null -> true
            normalized in KNOWN_ABIS -> normalized in device.abis
            normalized in KNOWN_DENSITIES -> normalized == device.densityBucket || normalized == "nodpi"
            LANG_TOKEN.matches(normalized) -> normalized.substringBefore("_r") in device.languages
            else -> true
        }
    }

    fun merge(
        archive: File,
        selectedNames: Set<String>,
        outputApk: File,
        workDir: File,
        onStage: (MergeStage) -> Unit,
    ) {
        val splitDir = File(workDir, "splits")
        val unsignedApk = File(workDir, "unsigned.apk")
        workDir.deleteRecursively()
        if (!splitDir.mkdirs()) throw IOException("Could not create temp directory")

        try {
            onStage(MergeStage.Extracting)
            val extracted = extractSelectedSplits(archive, selectedNames, splitDir)
            if (extracted == 0) throw IOException("No split APKs selected")

            onStage(MergeStage.Merging)
            ApkBundle().use { bundle ->
                bundle.loadApkDirectory(splitDir, false)
                val merged = bundle.mergeModules()
                merged.androidManifest?.let(::stripSplitMetadata)
                merged.writeApk(unsignedApk)
            }

            onStage(MergeStage.Signing)
            val key = ApkSigner.getSigningKey(createIfNeeded = true)
            outputApk.parentFile?.mkdirs()
            ApkSigner.sign(unsignedApk, outputApk, key)
        } finally {
            workDir.deleteRecursively()
        }
    }

    private fun extractSelectedSplits(archive: File, selectedNames: Set<String>, splitDir: File): Int {
        val canonicalRoot = splitDir.canonicalFile
        ZipFile(archive).use { zip ->
            val chosen = zip.entries().asSequence().filter { !it.isDirectory && it.name in selectedNames }.toList()
            chosen.forEach { entry -> copyZipEntry(zip, entry, splitDir, canonicalRoot) }
            return chosen.size
        }
    }

    private fun copyZipEntry(
        zip: ZipFile,
        entry: java.util.zip.ZipEntry,
        splitDir: File,
        canonicalRoot: File,
    ) {
        val dest = File(splitDir, entry.name.substringAfterLast('/')).canonicalFile
        require(dest.path.startsWith(canonicalRoot.path + File.separator)) {
            "Refusing unsafe zip entry: ${entry.name}"
        }
        zip.getInputStream(entry).use { input -> dest.outputStream().use { output -> input.copyTo(output) } }
    }

    private fun stripSplitMetadata(manifest: AndroidManifestBlock) {
        manifest.manifestElement?.apply {
            removeAttributesWithName("requiredSplitTypes")
            removeAttributesWithName("splitTypes")
        }
        val app = manifest.applicationElement ?: return
        app.removeAttributesWithName("isSplitRequired")
        app.removeElementsIf { element ->
            element.name == "meta-data" && AndroidManifestBlock.getAndroidNameValue(element) in SPLIT_METADATA_NAMES
        }
        manifest.refresh()
    }
}

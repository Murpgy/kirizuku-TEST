package moe.shizuku.manager.manage

import android.content.Context
import moe.shizuku.manager.utils.Shell
import moe.shizuku.manager.utils.ShizukuShell

/** Through `cmd appops`; every write is read back, as it exits 0 even for an op nobody may change. */
object AppOps {

    /** Curated [APP_OPS] first, then every other op the platform reports (#147). */
    internal fun readOps(context: Context, packageName: String, shell: Shell = ShizukuShell): List<AppOp> {
        val modes = parseOpModes(shell.output("cmd appops get $packageName") ?: shell.output("appops get $packageName"))

        // A curated op the platform did not print is shown at its default.
        val described = APP_OPS.map { choice ->
            AppOp(
                choice.name,
                context.getString(choice.label),
                context.getString(choice.note),
                modes[choice.name] ?: DEFAULT,
            )
        }

        val describedNames = described.mapTo(HashSet()) { it.name }
        val rest =
            modes.entries
                .filterNot { it.key in describedNames }
                .sortedBy { it.key }
                .map { (name, mode) -> AppOp(name, prettyOpName(name), null, mode) }

        return described + rest
    }

    /** Lines are `OP: mode` or `OP: mode; telemetry=...`, the first of a block possibly after `Uid mode:`. */
    internal fun parseOpModes(output: String?): LinkedHashMap<String, OpMode> {
        val modes = LinkedHashMap<String, OpMode>()
        output?.lineSequence()?.forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty()) return@forEach

            val fields = trimmed.split(':')
            if (fields.size < 2) return@forEach
            val op = fields[fields.size - 2].trim()
            if (!isOpName(op)) return@forEach

            modes[op] = OpMode.from(fields.last().trim().substringBefore(';').trim().substringBefore(' '))
        }
        return modes
    }

    /** READ_HEART_RATE -> "Read heart rate". */
    internal fun prettyOpName(name: String): String {
        if (!isOpName(name)) return name

        val words = name.split('_').filter { it.isNotEmpty() }
        if (words.isEmpty()) return name
        return words.joinToString(" ") { it.lowercase() }.replaceFirstChar { it.titlecase() }
    }

    private fun isOpName(text: String): Boolean =
        text.isNotEmpty() && text.all { it.isUpperCase() || it == '_' || it.isDigit() }

    private fun readOp(packageName: String, op: String, shell: Shell): OpMode {
        val output = shell.output("cmd appops get $packageName $op") ?: return DEFAULT
        val line = output.lineSequence().lastOrNull { it.isNotBlank() } ?: return DEFAULT
        val value = line.substringAfterLast(':').trim().substringBefore(';').trim().substringBefore(' ')
        return OpMode.from(value)
    }

    fun setOp(packageName: String, op: String, mode: OpMode, shell: Shell = ShizukuShell): Boolean {
        shell.ok("cmd appops set $packageName $op ${mode.id}")
        return readOp(packageName, op, shell) == mode
    }

    fun setOpBlocked(
        packageName: String,
        op: String,
        blocked: Boolean,
        shell: Shell = ShizukuShell,
    ): Boolean = setOp(packageName, op, if (blocked) DENY else ALLOW, shell)

    private fun readOpDenied(op: String, shell: Shell): Set<String> =
        parseOpDenied(shell.output("cmd appops query-op $op deny"))

    /** An unknown op makes `query-op` print an error, which must not count as a package. */
    internal fun parseOpDenied(output: String?): Set<String> =
        output
            ?.lineSequence()
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() && it.none { c -> c.isWhitespace() } && !it.startsWith("-") }
            ?.toSet() ?: emptySet()

    private fun installedPackageNames(shell: Shell): Set<String> =
        shell
            .output("pm list packages")
            ?.lineSequence()
            ?.map { it.trim().removePrefix("package:") }
            ?.filter { it.isNotEmpty() }
            ?.toSet() ?: emptySet()

    /** Op records outlive uninstalls, so counts are limited to installed packages. */
    fun readOpDeniedInstalled(op: String, shell: Shell = ShizukuShell): Set<String> =
        readOpDenied(op, shell) intersect installedPackageNames(shell)
}

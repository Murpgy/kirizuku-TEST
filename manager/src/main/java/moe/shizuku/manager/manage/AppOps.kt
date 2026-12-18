package moe.shizuku.manager.manage

import android.content.Context
import moe.shizuku.manager.users.UserId
import moe.shizuku.manager.users.UserPackage
import moe.shizuku.manager.users.Users
import moe.shizuku.manager.utils.Shell
import moe.shizuku.manager.utils.ShizukuShell

/** Through `cmd appops`; every write is read back, as it exits 0 even for an op nobody may change. */
object AppOps {

    /** Curated [APP_OPS] first, then every other op the platform reports (#147). */
    internal fun readOps(context: Context, app: UserPackage, shell: Shell = ShizukuShell): List<AppOp> {
        val target = "${app.user.shellArg()} ${app.packageName}"
        val modes = parseOpModes(shell.output("cmd appops get $target") ?: shell.output("appops get $target"))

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

    private fun readOp(app: UserPackage, op: String, shell: Shell): OpMode {
        val output = shell.output("cmd appops get ${app.user.shellArg()} ${app.packageName} $op") ?: return DEFAULT
        val line = output.lineSequence().lastOrNull { it.isNotBlank() } ?: return DEFAULT
        val value = line.substringAfterLast(':').trim().substringBefore(';').trim().substringBefore(' ')
        return OpMode.from(value)
    }

    /** `set [--user <USER_ID>] <PACKAGE> <OP> <MODE>`; without the user it acts in the foreground user. */
    fun setOp(app: UserPackage, op: String, mode: OpMode, shell: Shell = ShizukuShell): Boolean {
        shell.ok("cmd appops set ${app.user.shellArg()} ${app.packageName} $op ${mode.id}")
        return readOp(app, op, shell) == mode
    }

    fun setOpBlocked(
        app: UserPackage,
        op: String,
        blocked: Boolean,
        shell: Shell = ShizukuShell,
    ): Boolean = setOp(app, op, if (blocked) DENY else ALLOW, shell)

    /** Every user's at once: `query-op` reads `--user` and then ignores it, and prints bare package names. */
    private fun readOpDenied(op: String, shell: Shell): Set<String> =
        parseOpDenied(shell.output("cmd appops query-op $op deny"))

    /** [sure] needs no more asking; each of [toAsk] shares its package with another user's copy. */
    internal data class DeniedCopies(val sure: Set<UserPackage>, val toAsk: Set<UserPackage>)

    /**
     * Which copies the bare names of [denied] stand for: a name installed in one user only is that user's copy, and a
     * name installed in several has to be asked of each.
     */
    internal fun deniedCopies(denied: Set<String>, installed: Map<UserId, Set<String>>): DeniedCopies {
        val copies = installed.flatMap { (user, packages) -> (packages intersect denied).map { UserPackage(user, it) } }
        val shared = copies.groupingBy { it.packageName }.eachCount().filterValues { it > 1 }.keys
        val (toAsk, sure) = copies.partition { it.packageName in shared }
        return DeniedCopies(sure.toSet(), toAsk.toSet())
    }

    /** An unknown op makes `query-op` print an error, which must not count as a package. */
    internal fun parseOpDenied(output: String?): Set<String> =
        output
            ?.lineSequence()
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() && it.none { c -> c.isWhitespace() } && !it.startsWith("-") }
            ?.toSet() ?: emptySet()

    private fun installedPackageNames(user: UserId, shell: Shell): Set<String> =
        shell
            .output("pm list packages ${user.shellArg()}")
            ?.lineSequence()
            ?.map { it.trim().removePrefix("package:") }
            ?.filter { it.isNotEmpty() }
            ?.toSet() ?: emptySet()

    /** Op records outlive uninstalls, so counts are limited to installed copies. */
    fun readOpDeniedInstalled(
        op: String,
        users: Collection<UserId> = Users.all().map { it.id },
        shell: Shell = ShizukuShell,
    ): Set<UserPackage> {
        val denied = readOpDenied(op, shell)
        if (denied.isEmpty()) return emptySet()
        val copies = deniedCopies(denied, users.associateWith { installedPackageNames(it, shell) })
        return copies.sure + copies.toAsk.filter { readOp(it, op, shell) == DENY }
    }
}

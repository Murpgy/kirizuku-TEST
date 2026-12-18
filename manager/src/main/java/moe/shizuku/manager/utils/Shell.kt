package moe.shizuku.manager.utils

/** Runs commands as the shell user; features take one so a test can see which commands they run. */
interface Shell {
    /** Trimmed output, or null when the command could not run or printed nothing. */
    fun output(command: String): String?

    /** Whether the command exited 0, for commands that print nothing either way. */
    fun ok(command: String): Boolean
}

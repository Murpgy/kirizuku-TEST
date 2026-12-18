package moe.shizuku.manager.utils

/**
 * Records every command in order; [output] answers from [answer], and [ok] succeeds unless the command is [failing].
 */
class RecordingShell(
    private val failing: Set<String> = emptySet(),
    private val answer: (String) -> String? = { null },
) : Shell {
    val commands = mutableListOf<String>()

    override fun output(command: String): String? {
        commands += command
        return answer(command)
    }

    override fun ok(command: String): Boolean {
        commands += command
        return command !in failing
    }
}

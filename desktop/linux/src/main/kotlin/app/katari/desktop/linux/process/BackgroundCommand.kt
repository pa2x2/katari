package app.katari.desktop.linux.process

import java.io.IOException

/**
 * [command] at the lowest priority, killed by the kernel when the thread that started it ends, where the system's
 * setpriv can have it do so.
 */
internal fun lowPriorityCommand(command: List<String>): List<String> =
    endsWithStarter + listOf("nice", "-n", "19") + command

// setpriv comes with util-linux, which has had the option since 2.33; a system without either gets none
private val endsWithStarter: List<String> by lazy {
    val setpriv = listOf("setpriv", "--pdeathsig", "KILL")
    val works = try {
        ProcessBuilder(setpriv + "true")
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .start()
            .waitFor() == 0
    } catch (_: IOException) {
        false
    }
    if (works) setpriv else emptyList()
}

package app.katari.telemetry.freeze

/**
 * Reads an ANR trace, the dump of every thread Android writes when an app stops responding. Newer Android versions
 * start it with a `Subject:` line saying why. A thread's part starts with its quoted name and ends at a blank line. Its
 * `| state=` line gives its scheduler state and the CPU time it has used (`utm`, `stm`), its Java frames are the lines
 * that start with `at`, and the lines that start with `-` name the locks it holds or waits on; the rest describe the
 * thread or list its native frames.
 *
 * ```
 * Subject: Input dispatching timed out (… is not responding. Waited 5001ms for MotionEvent(…))
 *
 * "main" prio=5 tid=1 Blocked
 *   | group="main" sCount=1 ucsCount=0 flags=1 obj=0x72c1e9b0 self=0xb400007b2c87d7b0
 *   | state=S schedstat=( 7238817179 2525141124 10292 ) utm=671 stm=52 core=3 HZ=100
 *   at app.katari.Example.load(Example.kt:12)
 *   - waiting to lock <0x0e9a2b1c> (a java.lang.Object) held by thread 24
 *   native: #00 pc 000000000008f0d8  /apex/com.android.runtime/lib64/bionic/libc.so (__futex_wait+8)
 *   at android.os.Handler.handleCallback(Handler.java:991)
 * ```
 */
internal class ApplicationNotRespondingTrace(trace: String) {
    private val threads: List<List<String>> = threadParts(trace)

    /** Why Android decided the app stopped responding; null where the trace doesn't say. */
    val reason: String? = trace.lineSequence()
        .takeWhile { !it.startsWith(THREAD_START) }
        .firstOrNull { it.startsWith(SUBJECT) }
        ?.removePrefix(SUBJECT)

    val mainThreadStack: List<StackTraceElement> = threads.firstOrNull { it.first().startsWith(MAIN_THREAD_START) }
        .orEmpty()
        .mapNotNull { FRAME.matchEntire(it.trim())?.destructured }
        .map { (className, method, location) -> frame(className, method, location) }

    /** Every thread's name, state, Java frames and locks in the trace's order, without the native frames. */
    val javaThreads: String = threads.joinToString("\n\n") { lines ->
        lines.filterIndexed { index, line -> index == 0 || JAVA_LINE_PREFIXES.any(line::startsWith) }
            .joinToString("\n")
    }
}

private fun threadParts(trace: String): List<List<String>> {
    val parts = mutableListOf<MutableList<String>>()
    var current: MutableList<String>? = null
    trace.lineSequence().forEach { line ->
        when {
            line.startsWith(THREAD_START) -> current = mutableListOf(line).also(parts::add)
            line.isBlank() -> current = null
            else -> current?.add(line)
        }
    }
    return parts
}

private fun frame(className: String, method: String, location: String): StackTraceElement {
    if (location == NATIVE_METHOD) return StackTraceElement(className, method, null, NATIVE_LINE)
    val file = location.substringBefore(':').takeUnless { it == UNKNOWN_SOURCE }
    val line = location.substringAfter(':', "").toIntOrNull() ?: UNKNOWN_LINE
    return StackTraceElement(className, method, file, line)
}

private const val SUBJECT = "Subject: "
private const val THREAD_START = "\""
private const val MAIN_THREAD_START = "\"main\" "
private val JAVA_LINE_PREFIXES = listOf("  | state=", "  at ", "  - ")
private val FRAME = Regex("""at (.+)\.([^.(]+)\((.*)\)""")

private const val NATIVE_METHOD = "Native method"
private const val UNKNOWN_SOURCE = "Unknown Source"

// What StackTraceElement takes for a native method's line and for a line that isn't known
private const val NATIVE_LINE = -2
private const val UNKNOWN_LINE = -1

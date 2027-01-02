package app.katari.desktop.application.classdata

import java.nio.file.Path
import kotlin.io.path.bufferedWriter
import kotlin.io.path.readText

/**
 * A class list, as the JVM records one with `-XX:DumpLoadedClassList` and builds an archive from with
 * `-XX:SharedClassListFile`: the classes the platform's and the app's class loaders loaded, by name, and the
 * directives the JVM recorded for them, such as the lambdas it linked and the constant pool entries it resolved. A
 * directive is read once the classes it names are, so lists merge in the order each was recorded: a class or directive
 * already listed keeps its place, and one that is new goes after all that are listed. The resolved entries of a class
 * merge into one directive, which the list ends with, so a list grows no further than the classes it names however many
 * runs and builds it is merged from.
 *
 * The classes extensions' own class loaders loaded are left out. Their entries name each other by number, which a
 * merge would have to renumber, and they come from extension jars, which update apart from the app.
 */
internal class ClassList private constructor(
    // A class by its name, a directive by its whole line
    private val entries: Set<String>,
    // The constant pool entries resolved for each class, by its name
    private val resolved: Map<String, Set<String>>,
) {
    val classCount: Int = entries.count { !it.startsWith(DIRECTIVE) }

    /**
     * The classes the list records resolved constant pool entries for, from which a build links their call sites,
     * their lambdas among them. A run records them only as it ends, so the record of a run still going has none.
     */
    val resolvedClassCount: Int get() = resolved.size

    operator fun plus(other: ClassList): ClassList = ClassList(
        entries = entries + other.entries,
        resolved = (resolved.keys + other.resolved.keys).associateWith { name ->
            resolved[name].orEmpty() + other.resolved[name].orEmpty()
        },
    )

    /** The list with [other]'s resolved entries in place of its own. */
    fun withResolvedOf(other: ClassList): ClassList = ClassList(entries, other.resolved)

    fun hasResolvedOf(other: ClassList): Boolean = resolved == other.resolved

    /** The list with the resolved entries of the first half of the classes it records them for. */
    fun withHalfOfResolved(): ClassList =
        ClassList(entries, resolved.entries.take(resolved.size / 2).associate { it.toPair() })

    fun withoutResolved(): ClassList = ClassList(entries, emptyMap())

    /**
     * What another build of the app can build its archive from: the classes [isPresent] finds in that build, and the
     * entries resolved for them, of which the JVM skips those a changed class has elsewhere. The rest is recorded for
     * this build's code alone.
     */
    fun forBuildWith(isPresent: (className: String) -> Boolean): ClassList = ClassList(
        entries = entries.filterTo(LinkedHashSet()) { !it.startsWith(DIRECTIVE) && isPresent(it) },
        resolved = resolved.filterKeys(isPresent),
    )

    fun write(file: Path) {
        file.bufferedWriter().use { out ->
            var id = 0
            entries.forEach { entry ->
                out.append(if (entry.startsWith(DIRECTIVE)) entry else "$entry id: ${id++}").append('\n')
            }
            resolved.forEach { (name, indices) ->
                out.append(RESOLVED).append(name).append(' ').append(indices.joinToString(" ")).append('\n')
            }
        }
    }

    companion object {
        val EMPTY = ClassList(emptySet(), emptyMap())

        fun read(file: Path): ClassList = parse(file.readText())

        fun parse(text: String): ClassList {
            // A run still recording may have written its last line in part
            val complete = if (text.endsWith('\n')) text else text.substringBeforeLast('\n', "")
            val entries = LinkedHashSet<String>()
            val resolved = LinkedHashMap<String, MutableSet<String>>()
            complete.lineSequence().forEach { line ->
                when {
                    line.isBlank() || line.startsWith(COMMENT) -> Unit
                    line.startsWith(RESOLVED) -> {
                        val fields = line.removePrefix(RESOLVED).trim().split(' ')
                        resolved.getOrPut(fields.first()) { LinkedHashSet() } += fields.drop(1)
                    }
                    line.startsWith(DIRECTIVE) -> entries += line
                    UNREGISTERED_SOURCE !in line -> entries += line.substringBefore(' ')
                }
            }
            return ClassList(entries, resolved)
        }

        private const val COMMENT = "#"
        private const val DIRECTIVE = "@"
        private const val RESOLVED = "@cp "

        // Where a class of another class loader came from, which only the entries of such classes have
        private const val UNREGISTERED_SOURCE = " source: "
    }
}

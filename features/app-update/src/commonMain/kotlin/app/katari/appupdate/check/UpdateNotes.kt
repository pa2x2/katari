package app.katari.appupdate.check

/**
 * What an update brings, combined from the notes of every release it covers. Each release body is written as the
 * release-notes skill describes: optional `> ` warnings, then a `### ` heading for each kind of change, each over `- `
 * lines that may start with a bold area label such as `**Sync:**`.
 *
 * Kinds keep the order the changelog writes them in. Each lists the lines of every release, newest release first,
 * with the lines of one area together where that area first appears.
 */
data class UpdateNotes(
    /** Plain text to read before updating, newest release first. */
    val warnings: List<String>,
    /** Markdown a release has above its first kind besides warnings, as releases before the current rules had. */
    val prefaces: List<String>,
    /** What someone would update for, which major and minor releases sum up ahead of their changes. */
    val highlights: ChangeKind?,
    val kinds: List<ChangeKind>,
) {
    /** Whether there is more than warnings: the changes the update brings. */
    val hasChanges: Boolean get() = prefaces.isNotEmpty() || highlights != null || kinds.isNotEmpty()
}

data class ChangeKind(
    /** As the changelog writes it, such as `Fixed`, or `🐛 Fixed` in releases from before 2026-11-29. */
    val heading: String,
    val changes: List<Change>,
)

data class Change(
    /** The part of the app it changes, such as `Sync`; null in releases from before lines had labels. */
    val area: String?,
    /** One line of Markdown, without the area label. */
    val text: String,
)

/** [bodies] are the cleaned release notes, newest release first. */
fun combineReleaseNotes(bodies: List<String>): UpdateNotes {
    val releases = bodies.map(::parseRelease)
    val headings = mergedOrder(releases.map { release -> release.kinds.map { it.heading } })
    val kinds = headings.map { heading ->
        val changes = releases.flatMap { release ->
            release.kinds.filter { it.heading == heading }.flatMap { it.changes }
        }
        ChangeKind(heading, changes.groupedByArea())
    }
    val (highlights, others) = kinds.partition { it.heading == HIGHLIGHTS }
    return UpdateNotes(
        warnings = releases.flatMap { it.warnings },
        prefaces = releases.mapNotNull { it.preface },
        highlights = highlights.singleOrNull(),
        kinds = others,
    )
}

private class ParsedRelease(val warnings: List<String>, val preface: String?, val kinds: List<ChangeKind>)

private fun parseRelease(body: String): ParsedRelease {
    val warnings = mutableListOf<String>()
    val preface = mutableListOf<String>()
    val kinds = mutableListOf<Pair<String, MutableList<String>>>()
    var warning = mutableListOf<String>()
    fun endWarning() {
        if (warning.isNotEmpty()) warnings += warning.joinToString(" ")
        warning = mutableListOf()
    }
    for (line in body.lines()) {
        val changes = kinds.lastOrNull()?.second
        when {
            line.startsWith("### ") -> {
                endWarning()
                kinds += line.removePrefix("### ").trim() to mutableListOf()
            }
            // Older releases ended with a heading such as "## Based on Mihon 0.21.3", which belongs to no kind.
            line.startsWith("#") -> preface += line
            changes == null && line.startsWith(">") -> {
                val text = line.removePrefix(">").trim()
                if (text.isEmpty()) endWarning() else warning += text
            }
            changes == null -> {
                endWarning()
                preface += line
            }
            LIST_ITEM.containsMatchIn(line) -> changes += line.replace(LIST_ITEM, "").trim()
            line.isBlank() -> Unit
            // A list item wrapped onto more lines, as older releases wrote them
            line.first().isWhitespace() && changes.isNotEmpty() -> changes[changes.lastIndex] += " " + line.trim()
            else -> changes += line.trim()
        }
    }
    endWarning()
    return ParsedRelease(
        warnings = warnings,
        preface = preface.joinToString("\n").trim().ifEmpty { null },
        kinds = kinds.filter { it.second.isNotEmpty() }.map { (heading, changes) ->
            ChangeKind(heading, changes.map(::parseChange))
        },
    )
}

private fun parseChange(line: String): Change {
    val label = AREA_LABEL.find(line) ?: return Change(area = null, text = line)
    return Change(area = label.groupValues[1], text = line.substring(label.range.last + 1).trim())
}

/**
 * The headings of every release in one order. Each release writes its kinds in the changelog's order, so a heading new
 * to the merged list goes right after the heading its own release put before it.
 */
private fun mergedOrder(orders: List<List<String>>): List<String> {
    val merged = mutableListOf<String>()
    for (order in orders) {
        var next = 0
        for (heading in order) {
            val at = merged.indexOf(heading)
            if (at >= 0) {
                next = at + 1
            } else {
                merged.add(next, heading)
                next++
            }
        }
    }
    return merged
}

/** Changes to the same area move up to the first of them; changes without one keep their place. */
private fun List<Change>.groupedByArea(): List<Change> =
    withIndex()
        .groupBy({ (index, change) -> change.area ?: index }, { it.value })
        .values
        .flatten()

private const val HIGHLIGHTS = "Highlights"
private val LIST_ITEM = Regex("""^[-*] """)
private val AREA_LABEL = Regex("""^\*\*([^*]+?):\*\*""")

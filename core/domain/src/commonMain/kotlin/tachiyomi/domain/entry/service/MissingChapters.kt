package tachiyomi.domain.entry.service

import tachiyomi.domain.entry.model.EntryChapter
import kotlin.math.floor

/** [fromChapterOne] counts the chapters before the lowest as missing too; a later volume's numbering needn't start at 1. */
fun List<Double>.missingChaptersCount(fromChapterOne: Boolean = true): Int {
    if (this.isEmpty()) {
        return 0
    }

    val chapters = this
        // Ignore unknown chapter numbers
        .filterNot { it == -1.0 }
        // Convert to integers, as we cannot check if 16.5 is missing
        .map(Double::toInt)
        // Only keep unique chapters so that -1 or 16 are not counted multiple times
        .distinct()
        .sorted()

    if (chapters.isEmpty()) {
        return 0
    }

    var missingChaptersCount = 0
    var previousChapter = if (fromChapterOne) 0 else chapters.first() // The actual chapter number, not the array index

    // We go from 0 to lastChapter - Make sure to use the current index instead of the value
    for (i in chapters.indices) {
        val currentChapter = chapters[i]
        if (currentChapter > previousChapter + 1) {
            // Add the amount of missing chapters
            missingChaptersCount += currentChapter - previousChapter - 1
        }
        previousChapter = currentChapter
    }

    return missingChaptersCount
}

/**
 * Missing chapters of one entry's [this] chapters, counted within each section of its list so a volume that restarts its
 * numbering adds no gap. Only the section read first counts the chapters before its lowest. [complete] is every chapter
 * the entry has, when [this] leaves some out: those are hidden, not missing.
 */
fun List<EntryChapter>.missingChaptersCountByGroup(complete: List<EntryChapter> = this): Int {
    val held = HeldChapterNumbers(complete)
    return inSections(complete).sumOf { section ->
        val numbers = section.map(EntryChapter::chapterNumber)
        val fromChapterOne = section.any(held::isReadFirst)
        val first = if (fromChapterOne) 0.0 else numbers.filter { it >= 0 }.minOrNull() ?: 0.0
        val last = numbers.max()
        (numbers + held.around(section.first()).filter { it > first && it < last }).missingChaptersCount(fromChapterOne)
    }
}

/**
 * The chapter numbers a title has, which make no gap in a list that doesn't show them there. A filter may hide their
 * chapters, or another section may hold them: a source that gives some chapters of a volume no volume lists them after
 * it. [complete] is every chapter the title has.
 */
class HeldChapterNumbers(complete: List<EntryChapter>) {
    private val numbersByGroup: Map<String?, Set<Double>> = complete
        .filter(EntryChapter::isRecognizedNumber)
        .groupBy(keySelector = EntryChapter::groupKey, valueTransform = { floor(it.chapterNumber) })
        .mapValues { (_, numbers) -> numbers.toSet() }
    private val allNumbers = numbersByGroup.values.flatten().toSet()
    private val idsReadFirst = complete.groupBy(EntryChapter::entryId).values
        .flatMapTo(hashSetOf()) { ofEntry -> ofEntry.inSections().first().map(EntryChapter::id) }

    /** The numbers held in [chapter]'s section or beside it. Another volume's say nothing, as each may restart at 1. */
    fun around(chapter: EntryChapter): Set<Double> {
        val groupKey = chapter.groupKey ?: return allNumbers
        return numbersByGroup[groupKey].orEmpty() + numbersByGroup[null].orEmpty()
    }

    /** Whether [chapter] is in the section its title begins with, the only one that has to start at chapter 1. */
    fun isReadFirst(chapter: EntryChapter): Boolean = chapter.id in idsReadFirst
}

fun calculateChapterGap(higherChapter: EntryChapter?, lowerChapter: EntryChapter?): Int {
    if (higherChapter == null || lowerChapter == null) return 0
    if (!higherChapter.isRecognizedNumber || !lowerChapter.isRecognizedNumber) return 0
    return calculateChapterGap(higherChapter.chapterNumber, lowerChapter.chapterNumber)
}

fun calculateChapterGap(higherChapterNumber: Double, lowerChapterNumber: Double): Int {
    if (higherChapterNumber < 0.0 || lowerChapterNumber < 0.0) return 0
    return floor(higherChapterNumber).toInt() - floor(lowerChapterNumber).toInt() - 1
}

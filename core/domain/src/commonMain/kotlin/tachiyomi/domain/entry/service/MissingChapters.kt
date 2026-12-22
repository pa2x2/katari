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
 * the entry has, when [this] leaves some out.
 */
fun List<EntryChapter>.missingChaptersCountByGroup(complete: List<EntryChapter> = this): Int {
    val heldElsewhere = ChapterNumbersHeldElsewhere(complete)
    return inSections(complete)
        .withIndex()
        .sumOf { (index, section) ->
            val numbers = section.map(EntryChapter::chapterNumber)
            val first = if (index == 0) 0.0 else numbers.filter { it >= 0 }.minOrNull() ?: 0.0
            val last = numbers.max()
            (numbers + heldElsewhere.of(section.first()).filter { it > first && it < last })
                .missingChaptersCount(fromChapterOne = index == 0)
        }
}

/**
 * The numbers that aren't missing from a section of a chapter list although another section holds them: a source that
 * gives some chapters of a volume no volume lists them after it, and the numbers they leave there are no gap.
 */
class ChapterNumbersHeldElsewhere(chapters: List<EntryChapter>) {
    private val numbersByGrouped: Map<Boolean, List<Double>> = chapters
        .filter(EntryChapter::isRecognizedNumber)
        .groupBy(keySelector = { it.groupKey != null }, valueTransform = { floor(it.chapterNumber) })
        .mapValues { (_, numbers) -> numbers.distinct() }

    /** For [chapter]'s section: the numbers of the chapters in no group when it is in one, else those of the groups'. */
    fun of(chapter: EntryChapter): List<Double> = numbersByGrouped[chapter.groupKey == null].orEmpty()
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

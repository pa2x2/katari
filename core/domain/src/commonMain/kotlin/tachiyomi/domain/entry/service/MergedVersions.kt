package tachiyomi.domain.entry.service

import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.EntryProgressState

/*
 * A versions merge holds copies of one story, so its list, Continue, viewers and downloads all walk one chapter per
 * number. Each chapter shows the copy of the title being read, which is the one whose copy was last chosen; another
 * title's copy fills a number that title lacks. Reading such a fill-in chooses nothing, so it leaves reading where it
 * was instead of hopping between translations.
 */

/**
 * One chapter of a versions merge. [versions] holds every title's copy, the one shown and opened first; a title that
 * lists the chapter from several scanlators adds each.
 */
data class VersionedChapter(val versions: List<EntryChapter>) {
    init {
        require(versions.isNotEmpty()) { "A chapter has at least one copy" }
    }

    val shown: EntryChapter
        get() = versions.first()

    /** Read state is shared by every copy, so a chapter read in any title counts as read. */
    val read: Boolean
        get() = versions.any(EntryChapter::read)
}

/** What decides a merged entry's reading order besides its chapters. */
data class MergedReading(
    val kind: MergeKind,
    /** The title whose copies a versions merge shows and reads first; null before anything was read. */
    val readingMemberId: Long?,
    /** The copy open in a viewer, which stands for its chapter even beside a copy from another scanlator. */
    val openChapterId: Long? = null,
    /** The language being read, whose copy of a chapter comes first; null when nothing read stated one. */
    val language: String? = null,
) {
    companion object {
        /** A single title, or titles read one after another. */
        val Parts = MergedReading(MergeKind.PARTS, readingMemberId = null)

        /** A merge of [kind] holding [chapters], as the list or Continue reads it from [progress]. */
        fun fromProgress(
            kind: MergeKind,
            entry: Entry,
            chapters: List<EntryChapter>,
            progress: List<EntryProgressState>,
        ): MergedReading {
            val readingMemberId =
                if (kind == MergeKind.VERSIONS) chapters.readingMemberId(entry, progress) else null
            return MergedReading(
                kind,
                readingMemberId,
                language = chapters.lastReadLanguage(progress, readingMemberId),
            )
        }

        /**
         * A merge of [kind] holding [chapters] as a viewer showing [open] reads it: on from [open]'s title and in its
         * language when it was chosen among other copies, else on in those [progress] says are being read.
         */
        fun viewing(
            kind: MergeKind,
            entry: Entry,
            chapters: List<EntryChapter>,
            progress: List<EntryProgressState>,
            open: EntryChapter,
        ): MergedReading {
            if (kind != MergeKind.VERSIONS) {
                return MergedReading(kind, open.entryId, open.id, chapters.languageReadOnFrom(open, progress))
            }
            val shared = chapters.sharedCopyIds(entry)
            val readingMemberId = open.entryId.takeIf { open.id in shared }
                ?: progress.lastChosenMemberId(shared)
                ?: open.entryId
            return MergedReading(
                kind,
                readingMemberId,
                openChapterId = open.id,
                language = if (readingMemberId == open.entryId) {
                    chapters.languageReadOnFrom(open, progress, readingMemberId)
                } else {
                    chapters.lastReadLanguage(progress, readingMemberId)
                },
            )
        }
    }
}

/**
 * The title being read among [this] chapters of a versions merge: the one whose copy was last opened, by [progress],
 * where another title has the chapter too. Null before anything was read.
 */
fun List<EntryChapter>.readingMemberId(entry: Entry, progress: List<EntryProgressState>): Long? =
    progress.lastChosenMemberId(sharedCopyIds(entry))

private fun List<EntryProgressState>.lastChosenMemberId(sharedCopyIds: Set<Long>): Long? {
    val opened = filter { it.locatorUpdatedAt > 0 }
    // When only fill-ins were read, or progress names no chapter, the title last opened is the one being read
    return opened.filter { it.chapterId in sharedCopyIds }.ifEmpty { opened }
        .maxByOrNull(EntryProgressState::locatorUpdatedAt)
        ?.entryId
}

/** The copies of [this] chapters of a versions merge that another title has too, where reading one is a choice. */
private fun List<EntryChapter>.sharedCopyIds(entry: Entry): Set<Long> =
    versionedForReading(entry, map(EntryChapter::entryId).distinct(), MergedReading(MergeKind.VERSIONS, null))
        .filter { chapter -> chapter.versions.distinctBy(EntryChapter::entryId).size > 1 }
        .flatMapTo(hashSetOf()) { chapter -> chapter.versions.map(EntryChapter::id) }

/**
 * [this] chapters of a versions merge, one per chapter in reading order, oldest first. [memberIds] are the titles in
 * merge order; the copies in [reading]'s language come first, then those of its title, then each title's in merge
 * order.
 *
 * Titles are laid over one another rather than sorted by number, so volumes whose numbering restarts and chapters
 * without a number keep their place: a chapter only one title has goes right after the chapter before it in that title.
 * [complete] is every chapter the titles have, when [this] leaves some out.
 */
fun List<EntryChapter>.versionedForReading(
    entry: Entry,
    memberIds: List<Long>,
    reading: MergedReading,
    complete: List<EntryChapter> = this,
): List<VersionedChapter> {
    val readingMemberId = reading.readingMemberId
    val chaptersByMember = groupBy(EntryChapter::entryId)
    val completeByMember = complete.groupBy(EntryChapter::entryId)
    val memberOrder = (listOfNotNull(readingMemberId) + memberIds + chaptersByMember.keys)
        .distinct()
        .filter(chaptersByMember::containsKey)
    val comparator = Comparator(getChapterSort(entry, sortDescending = false))

    val sequence = mutableListOf<MutableList<EntryChapter>>()
    val byKey = HashMap<ChapterNumberKey, MutableList<EntryChapter>>()
    memberOrder.forEach { memberId ->
        val chapters = chaptersByMember.getValue(memberId)
            .sortedByGroup(comparator, descending = false, completeByMember.getValue(memberId))
        val keyOf = chapters.versionKeys()
        var insertAt = 0
        chapters.forEach { chapter ->
            val key = keyOf(chapter)
            val existing = key?.let(byKey::get)
            if (existing != null) {
                existing += chapter
                insertAt = sequence.indexOfFrom(existing, insertAt) + 1
            } else {
                val versions = mutableListOf(chapter)
                sequence.add(insertAt++, versions)
                if (key != null) byKey[key] = versions
            }
        }
    }
    return sequence.map { versions ->
        if (reading.language != null) versions.sortBy { it.language != reading.language }
        val open = versions.indexOfFirst { it.id == reading.openChapterId }
        if (open > 0) versions.add(0, versions.removeAt(open))
        VersionedChapter(versions)
    }
}

/**
 * The key a title's chapter shares with its copies in other titles. Titles split into volumes differently, or not at
 * all, so the number alone matches unless the title restarts its numbering in each volume, which its chapters in one
 * language tell. Chapters without a number match nothing.
 */
internal fun List<EntryChapter>.versionKeys(): (EntryChapter) -> ChapterNumberKey? {
    val restartsNumbering = filter(EntryChapter::isRecognizedNumber)
        .groupBy { it.language to it.chapterNumber }
        .values
        .any { copies -> copies.distinctBy(EntryChapter::groupKey).size > 1 }
    return { chapter ->
        when {
            !chapter.isRecognizedNumber -> null
            restartsNumbering -> chapter.numberKey
            else -> ChapterNumberKey(groupKey = null, number = chapter.chapterNumber)
        }
    }
}

/** Where [element] sits, looked for from [from] onwards first, since a title's chapters mostly follow one another. */
private fun <T> List<T>.indexOfFrom(element: T, from: Int): Int {
    for (index in from until size) if (this[index] === element) return index
    return indexOfFirst { it === element }
}

/** [this] chapters of a versions merge as the chapter list shows them: [versionedForReading], newest first when sorted so. */
fun List<EntryChapter>.versionedForDisplay(
    entry: Entry,
    memberIds: List<Long>,
    reading: MergedReading,
    complete: List<EntryChapter> = this,
): List<VersionedChapter> {
    val ordered = versionedForReading(entry, memberIds, reading, complete)
    return if (entry.sortDescending()) ordered.asReversed() else ordered
}

/**
 * The chapter Continue opens when none is in progress, [isRead] telling which copies are done. A versions merge goes on
 * after the last chapter read in any title, from [reading]'s title when it has it; parts go on with the first chapter
 * in reading order that is unread in every language.
 */
fun List<EntryChapter>.firstToContinue(
    entry: Entry,
    reading: MergedReading,
    isRead: (EntryChapter) -> Boolean = EntryChapter::read,
): EntryChapter? {
    val memberIds = map(EntryChapter::entryId).distinct()
    return when (reading.kind) {
        MergeKind.VERSIONS -> {
            val chapters = versionedForReading(entry, memberIds, reading)
            val lastRead = chapters.indexOfLast { chapter -> chapter.versions.any(isRead) }
            chapters.getOrNull(lastRead + 1)?.shown
        }
        MergeKind.PARTS -> {
            val readElsewhere = readInAnotherLanguage(isRead)
            sortedForReading(entry, reading, memberIds).firstOrNull { !isRead(it) && it.id !in readElsewhere }
        }
    }
}

/**
 * The chapter Continue opens, given the ids of the [begun] chapters, which hold a place partway through, the one saved
 * last first. Without one it is [firstToContinue]. In a versions merge a place left in another title was left behind
 * when reading went on in [reading]'s, so it only counts for a chapter that title lacks. With nothing left to read
 * after the last chapter read, Continue offers that title's own copy of the chapter left behind.
 */
fun List<EntryChapter>.chapterToContinue(
    entry: Entry,
    reading: MergedReading,
    begun: List<Long>,
): EntryChapter? {
    val byId = associateBy(EntryChapter::id)
    val places = begun.mapNotNull(byId::get)
    if (places.isEmpty() || reading.kind != MergeKind.VERSIONS) {
        return places.firstOrNull() ?: firstToContinue(entry, reading)
    }
    val versions = versionedForReading(entry, map(EntryChapter::entryId).distinct(), reading)
        .flatMap { chapter -> chapter.versions.map { it.id to chapter } }
        .toMap()
    fun copiesInReadTitle(place: EntryChapter) =
        versions.getValue(place.id).versions.filter { it.entryId == reading.readingMemberId }

    return places.firstOrNull { it.entryId == reading.readingMemberId || copiesInReadTitle(it).isEmpty() }
        ?: firstToContinue(entry, reading)
        ?: places.firstNotNullOfOrNull { place ->
            copiesInReadTitle(place).firstOrNull().takeUnless { versions.getValue(place.id).read }
        }
}

/**
 * [chapters] with every other title's copy of them among [this] chapters of a versions merge, which share their read
 * state.
 */
fun List<EntryChapter>.withAllVersionsOf(chapters: Collection<EntryChapter>, entry: Entry): List<EntryChapter> {
    val ids = chapters.mapTo(hashSetOf(), EntryChapter::id)
    val memberIds = map(EntryChapter::entryId).distinct()
    val copies = versionedForReading(entry, memberIds, MergedReading(MergeKind.VERSIONS, readingMemberId = null))
        .filter { chapter -> chapter.versions.any { it.id in ids } }
        .flatMap(VersionedChapter::versions)
    return (chapters + copies).distinctBy(EntryChapter::id)
}

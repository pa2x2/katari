package app.katari.baselineprofile.library

import kotlin.random.Random
import kotlin.random.nextInt

/**
 * A backup of a library like one used for a while: manga, anime and books, some not started, some read part way with a
 * chapter left open, some finished or caught up, in categories and outside them, with one merged title. Titles come
 * from sources that aren't installed, so the library also shows them as missing their extension.
 *
 * Field numbers are those of the app's backup models (features/backup `models/`), which never reuse a number.
 */
internal class SampleLibraryBackup(private val coverUrl: (index: Int) -> String) {

    fun encode(now: Long): ByteArray = ProtoMessage().apply {
        CATEGORIES.forEachIndexed { index, name ->
            message(BACKUP_CATEGORIES) {
                string(CATEGORY_NAME, name)
                varint(CATEGORY_ORDER, index + 1L)
            }
        }
        SOURCES.forEach { source ->
            message(BACKUP_SOURCES) {
                string(SOURCE_NAME, source.name)
                varint(SOURCE_ID, source.id)
            }
        }
        val random = Random(SEED)
        titles().forEachIndexed { index, title -> message(BACKUP_ENTRIES) { entry(index, title, random, now) } }
        varint(BACKUP_CREATED_AT, now)
    }.toByteArray()

    private fun ProtoMessage.entry(index: Int, title: String, random: Random, now: Long) {
        val type = TYPES[index % TYPES.size]
        val source = SOURCES[type.ordinal]
        val url = "/title/$index"
        val chapterCount = random.nextInt(type.chapters)
        val reading = Reading.entries[random.nextInt(Reading.entries.size)]
        val readCount = when (reading) {
            Reading.NOT_STARTED -> 0
            Reading.PART_WAY -> random.nextInt(1, chapterCount)
            Reading.CAUGHT_UP -> chapterCount - random.nextInt(1, 4).coerceAtMost(chapterCount - 1)
            Reading.FINISHED -> chapterCount
        }
        val lastActivity = now - random.nextLong(HOUR, 400 * DAY)

        varint(ENTRY_SOURCE, source.id)
        string(ENTRY_URL, url)
        string(ENTRY_TITLE, title)
        string(ENTRY_AUTHOR, AUTHORS[index % AUTHORS.size])
        string(ENTRY_DESCRIPTION, "A sample ${type.label} for profiling the library.")
        GENRES.shuffled(random).take(3).forEach { string(ENTRY_GENRE, it) }
        varint(ENTRY_STATUS, random.nextLong(1, 7))
        string(ENTRY_THUMBNAIL_URL, coverUrl(index))
        varint(ENTRY_DATE_ADDED, lastActivity - random.nextLong(DAY, 300 * DAY))
        varint(ENTRY_LAST_UPDATE, now - random.nextLong(HOUR, 60 * DAY))
        bool(ENTRY_INITIALIZED, true)
        varint(ENTRY_TYPE, type.ordinal.toLong())
        // Every fourth title stays outside categories, in the Default tab
        val category = index % (CATEGORIES.size + 1)
        if (category != 0) varint(ENTRY_CATEGORIES, category.toLong())
        if (index == MERGE_TARGET || index == MERGE_MEMBER) {
            varint(ENTRY_MERGE_TARGET_SOURCE, SOURCES[TYPES[MERGE_TARGET % TYPES.size].ordinal].id)
            string(ENTRY_MERGE_TARGET_URL, "/title/$MERGE_TARGET")
            varint(ENTRY_MERGE_POSITION, if (index == MERGE_TARGET) 0L else 1L)
        }

        for (number in 1..chapterCount) {
            val chapterUrl = "$url/$number"
            val read = number <= readCount
            val readAt = lastActivity - (readCount - number) * HOUR
            message(ENTRY_CHAPTERS) {
                string(CHAPTER_URL, chapterUrl)
                string(CHAPTER_NAME, "${type.childName} $number")
                bool(CHAPTER_READ, read)
                bool(CHAPTER_BOOKMARK, random.nextInt(40) == 0)
                varint(CHAPTER_DATE_FETCH, lastActivity - (chapterCount - number) * DAY)
                varint(CHAPTER_DATE_UPLOAD, lastActivity - (chapterCount - number) * 7 * DAY)
                double(CHAPTER_NUMBER, number.toDouble())
                varint(CHAPTER_SOURCE_ORDER, (chapterCount - number).toLong())
            }
            if (read) {
                message(ENTRY_HISTORY) {
                    string(HISTORY_URL, chapterUrl)
                    varint(HISTORY_LAST_READ, readAt)
                    varint(HISTORY_READ_DURATION, random.nextLong(60_000, 1_800_000))
                }
                message(ENTRY_PROGRESS_STATES) { progress(type, chapterUrl, finished = true, readAt, random) }
            } else if (number == readCount + 1 && reading == Reading.PART_WAY) {
                message(ENTRY_PROGRESS_STATES) { progress(type, chapterUrl, finished = false, lastActivity, random) }
            }
        }
    }

    private fun ProtoMessage.progress(type: Type, chapterUrl: String, finished: Boolean, at: Long, random: Random) {
        string(PROGRESS_RESOURCE_KEY, chapterUrl)
        string(PROGRESS_SOURCE_CHILD_KEY, chapterUrl)
        string(PROGRESS_LOCATOR_KIND, type.locatorKind)
        val fraction = if (finished) 1.0 else random.nextDouble(0.1, 0.9)
        when (type) {
            Type.MANGA -> {
                val pages = random.nextLong(15, 60)
                varint(PROGRESS_POSITION, ((pages - 1) * fraction).toLong())
                varint(PROGRESS_EXTENT, pages)
            }
            Type.ANIME -> {
                val duration = random.nextLong(20, 26) * 60_000
                varint(PROGRESS_POSITION, (duration * fraction).toLong())
                varint(PROGRESS_EXTENT, duration)
            }
            Type.BOOK -> Unit
        }
        double(PROGRESS_PROGRESSION, fraction)
        bool(PROGRESS_COMPLETED, finished)
        varint(PROGRESS_LOCATOR_UPDATED_AT, at)
        varint(PROGRESS_COMPLETION_UPDATED_AT, at)
    }

    private enum class Type(
        val label: String,
        val childName: String,
        val locatorKind: String,
        val chapters: IntRange,
    ) {
        // In EntryType's order, whose ordinal the backup stores
        MANGA("comic", "Chapter", "page", 5..300),
        ANIME("show", "Episode", "time", 3..60),
        BOOK("book", "Chapter", "book", 5..80),
    }

    private enum class Reading { NOT_STARTED, PART_WAY, CAUGHT_UP, FINISHED }

    private class Source(val id: Long, val name: String)

    companion object {
        const val TITLE_COUNT = 200

        /** Every title the backup holds, in library order by name. */
        fun titles(): List<String> = ADJECTIVES.flatMap { adjective -> NOUNS.map { noun -> "$adjective $noun" } }
            .take(TITLE_COUNT)

        private const val SEED = 20261221
        private const val HOUR = 3_600_000L
        private const val DAY = 24 * HOUR
        private const val MERGE_TARGET = 10
        private const val MERGE_MEMBER = 20

        private val TYPES = listOf(Type.MANGA, Type.MANGA, Type.MANGA, Type.ANIME, Type.BOOK)
        private val SOURCES = listOf(
            Source(7_100_000_001L, "Sample Comics"),
            Source(7_100_000_002L, "Sample Shows"),
            Source(7_100_000_003L, "Sample Books"),
        )
        private val CATEGORIES = listOf("Reading", "Plan to read", "Finished")
        private val AUTHORS = listOf("A. Rowan", "B. Sato", "C. Ilves", "D. Moreau", "E. Okafor")
        private val GENRES = listOf("Action", "Comedy", "Drama", "Fantasy", "Mystery", "Romance", "Sci-fi", "Slice of life")
        private val ADJECTIVES = listOf(
            "Amber", "Bright", "Crimson", "Distant", "Endless", "Fallen", "Golden", "Hidden", "Iron", "Jade",
            "Kind", "Lost", "Midnight", "Northern", "Open", "Pale", "Quiet", "Restless", "Silver", "Twin",
        )
        private val NOUNS = listOf(
            "Archive", "Bridge", "Crown", "Garden", "Harbor", "Lantern", "Orchard", "River", "Tower", "Voyage",
        )

        // Backup
        private const val BACKUP_CATEGORIES = 2
        private const val BACKUP_SOURCES = 101
        private const val BACKUP_ENTRIES = 203
        private const val BACKUP_CREATED_AT = 205

        // BackupCategory
        private const val CATEGORY_NAME = 1
        private const val CATEGORY_ORDER = 2

        // BackupSource
        private const val SOURCE_NAME = 1
        private const val SOURCE_ID = 2

        // BackupEntry
        private const val ENTRY_SOURCE = 1
        private const val ENTRY_URL = 2
        private const val ENTRY_TITLE = 3
        private const val ENTRY_AUTHOR = 5
        private const val ENTRY_DESCRIPTION = 6
        private const val ENTRY_GENRE = 7
        private const val ENTRY_STATUS = 8
        private const val ENTRY_THUMBNAIL_URL = 9
        private const val ENTRY_DATE_ADDED = 10
        private const val ENTRY_CHAPTERS = 11
        private const val ENTRY_CATEGORIES = 12
        private const val ENTRY_HISTORY = 17
        private const val ENTRY_INITIALIZED = 24
        private const val ENTRY_MERGE_TARGET_SOURCE = 26
        private const val ENTRY_MERGE_TARGET_URL = 27
        private const val ENTRY_MERGE_POSITION = 28
        private const val ENTRY_LAST_UPDATE = 33
        private const val ENTRY_PROGRESS_STATES = 36
        private const val ENTRY_TYPE = 100

        // BackupChapter
        private const val CHAPTER_URL = 1
        private const val CHAPTER_NAME = 2
        private const val CHAPTER_READ = 4
        private const val CHAPTER_BOOKMARK = 5
        private const val CHAPTER_DATE_FETCH = 7
        private const val CHAPTER_DATE_UPLOAD = 8
        private const val CHAPTER_NUMBER = 9
        private const val CHAPTER_SOURCE_ORDER = 10

        // BackupHistory
        private const val HISTORY_URL = 1
        private const val HISTORY_LAST_READ = 2
        private const val HISTORY_READ_DURATION = 3

        // BackupEntryProgressState
        private const val PROGRESS_RESOURCE_KEY = 2
        private const val PROGRESS_SOURCE_CHILD_KEY = 3
        private const val PROGRESS_LOCATOR_KIND = 5
        private const val PROGRESS_POSITION = 6
        private const val PROGRESS_EXTENT = 7
        private const val PROGRESS_PROGRESSION = 8
        private const val PROGRESS_COMPLETED = 11
        private const val PROGRESS_LOCATOR_UPDATED_AT = 12
        private const val PROGRESS_COMPLETION_UPDATED_AT = 13
    }
}

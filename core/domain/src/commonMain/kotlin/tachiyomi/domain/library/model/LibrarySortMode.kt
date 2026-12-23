package tachiyomi.domain.library.model

import tachiyomi.domain.category.model.Category

/** [reshuffle] says when a [Type.Random] sort draws a new order by itself; other sorts keep it for when Random returns. */
data class LibrarySort(
    val type: Type,
    val direction: Direction,
    val reshuffle: Reshuffle = Reshuffle.WhenChosen,
) : FlagWithMask {

    override val flag: Long
        get() = type.flag or direction.flag or reshuffle.flag

    override val mask: Long
        get() = type.mask or direction.mask or reshuffle.mask

    val isAscending: Boolean
        get() = direction == Direction.Ascending

    sealed class Type(
        override val flag: Long,
    ) : FlagWithMask {

        override val mask: Long = 0b00111100L

        data object Alphabetical : Type(0b00000000)
        data object LastRead : Type(0b00000100)
        data object UnreadCount : Type(0b00001100)
        data object TotalChapters : Type(0b00010000)
        data object LatestChapter : Type(0b00010100)
        data object ChapterFetchDate : Type(0b00011000)
        data object DateAdded : Type(0b00011100)
        data object Rating : Type(0b00100000)
        data object Random : Type(0b00111100)

        /** The direction the sort starts in when chosen. */
        val firstDirection: Direction
            get() = when (this) {
                Alphabetical, Random -> Direction.Ascending
                LastRead, UnreadCount, TotalChapters, LatestChapter, ChapterFetchDate, DateAdded, Rating ->
                    Direction.Descending
            }

        companion object {
            // Last update check, a second sort in ChapterFetchDate's order, which stored choices still name
            private const val LAST_UPDATE_CHECK_FLAG = 0b00001000L

            fun valueOf(flag: Long): Type {
                return types.find { type -> type.flag == flag and type.mask }
                    ?: ChapterFetchDate.takeIf { flag and it.mask == LAST_UPDATE_CHECK_FLAG }
                    ?: default.type
            }
        }
    }

    sealed class Direction(
        override val flag: Long,
    ) : FlagWithMask {

        override val mask: Long = 0b01000000L

        data object Ascending : Direction(0b01000000)
        data object Descending : Direction(0b00000000)

        companion object {
            fun valueOf(flag: Long): Direction {
                return directions.find { direction -> direction.flag == flag and direction.mask } ?: default.direction
            }
        }
    }

    sealed class Reshuffle(
        override val flag: Long,
    ) : FlagWithMask {

        override val mask: Long = 0b0111_0000_0000L

        /** Only choosing Random draws a new order. */
        data object WhenChosen : Reshuffle(0b0000_0000_0000)
        data object EachLaunch : Reshuffle(0b0001_0000_0000)
        data object Daily : Reshuffle(0b0010_0000_0000)
        data object Weekly : Reshuffle(0b0011_0000_0000)

        /** An entry the order covers got fully read since the order was drawn. */
        data object EntryRead : Reshuffle(0b0100_0000_0000)

        companion object {
            fun valueOf(flag: Long): Reshuffle {
                return reshuffles.find { reshuffle -> reshuffle.flag == flag and reshuffle.mask } ?: WhenChosen
            }
        }
    }

    object Serializer {
        fun deserialize(serialized: String): LibrarySort {
            return LibrarySort.deserialize(serialized)
        }

        fun serialize(value: LibrarySort): String {
            return value.serialize()
        }
    }

    companion object {
        val types by lazy {
            setOf(
                Type.Alphabetical,
                Type.LastRead,
                Type.UnreadCount,
                Type.TotalChapters,
                Type.LatestChapter,
                Type.ChapterFetchDate,
                Type.DateAdded,
                Type.Rating,
                Type.Random,
            )
        }
        val directions by lazy { setOf(Direction.Ascending, Direction.Descending) }
        val reshuffles by lazy {
            listOf(Reshuffle.WhenChosen, Reshuffle.EachLaunch, Reshuffle.Daily, Reshuffle.Weekly, Reshuffle.EntryRead)
        }
        val default = LibrarySort(Type.Alphabetical, Direction.Ascending)

        fun valueOf(flag: Long?): LibrarySort {
            if (flag == null) return default
            return LibrarySort(
                Type.valueOf(flag),
                Direction.valueOf(flag),
                Reshuffle.valueOf(flag),
            )
        }

        fun deserialize(serialized: String): LibrarySort {
            if (serialized.isEmpty()) return default
            return try {
                val values = serialized.split(",")
                val type = when (values[0]) {
                    "ALPHABETICAL" -> Type.Alphabetical
                    "LAST_READ" -> Type.LastRead
                    "UNREAD_COUNT" -> Type.UnreadCount
                    "TOTAL_CHAPTERS" -> Type.TotalChapters
                    "LATEST_CHAPTER" -> Type.LatestChapter
                    // LAST_MANGA_UPDATE was a second sort in the same order
                    "CHAPTER_FETCH_DATE", "LAST_MANGA_UPDATE" -> Type.ChapterFetchDate
                    "DATE_ADDED" -> Type.DateAdded
                    "RATING" -> Type.Rating
                    "RANDOM" -> Type.Random
                    else -> Type.Alphabetical
                }
                val ascending = if (values[1] == "ASCENDING") Direction.Ascending else Direction.Descending
                // Absent before the reshuffle choice existed, and in sorts written by Mihon.
                val reshuffle = when (values.getOrNull(2)) {
                    "EACH_LAUNCH" -> Reshuffle.EachLaunch
                    "DAILY" -> Reshuffle.Daily
                    "WEEKLY" -> Reshuffle.Weekly
                    "ENTRY_READ" -> Reshuffle.EntryRead
                    else -> Reshuffle.WhenChosen
                }
                LibrarySort(type, ascending, reshuffle)
            } catch (e: Exception) {
                default
            }
        }
    }

    fun serialize(): String {
        val type = when (type) {
            Type.Alphabetical -> "ALPHABETICAL"
            Type.LastRead -> "LAST_READ"
            Type.UnreadCount -> "UNREAD_COUNT"
            Type.TotalChapters -> "TOTAL_CHAPTERS"
            Type.LatestChapter -> "LATEST_CHAPTER"
            Type.ChapterFetchDate -> "CHAPTER_FETCH_DATE"
            Type.DateAdded -> "DATE_ADDED"
            Type.Rating -> "RATING"
            Type.Random -> "RANDOM"
        }
        val direction = if (direction == Direction.Ascending) "ASCENDING" else "DESCENDING"
        val reshuffle = when (reshuffle) {
            Reshuffle.WhenChosen -> return "$type,$direction"
            Reshuffle.EachLaunch -> "EACH_LAUNCH"
            Reshuffle.Daily -> "DAILY"
            Reshuffle.Weekly -> "WEEKLY"
            Reshuffle.EntryRead -> "ENTRY_READ"
        }
        return "$type,$direction,$reshuffle"
    }
}

val Category?.sort: LibrarySort
    get() = LibrarySort.valueOf(this?.flags)

fun Category?.effectiveLibrarySort(globalSort: LibrarySort): LibrarySort {
    return this
        ?.takeIf { !it.isSystemCategory }
        ?.sort
        ?: globalSort
}

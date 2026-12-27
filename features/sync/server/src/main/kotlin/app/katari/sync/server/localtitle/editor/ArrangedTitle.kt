package app.katari.sync.server.localtitle.editor

import app.katari.core.common.chapter.chapterVolume
import app.katari.localtitle.chapter.ChapterInside
import app.katari.localtitle.chapter.FoundChapter
import app.katari.localtitle.details.LocalTitleDetails
import app.katari.localtitle.details.LocalTitleDetailsFile
import app.katari.localtitle.details.TitlePicture
import app.katari.localtitle.file.TitleFilePath
import app.katari.localtitle.file.isAudioFile
import app.katari.localtitle.file.isChapterFile
import app.katari.localtitle.file.isHiddenFile
import app.katari.localtitle.file.isPictureFile
import app.katari.localtitle.file.isSubtitleFile
import app.katari.sync.server.localtitle.StoredChapters
import app.katari.sync.server.localtitle.StoredLocalTitle
import app.katari.sync.server.localtitle.TitleContent
import app.katari.sync.server.localtitle.TitleFolder
import app.katari.sync.server.localtitle.TitleInside
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.JsonPrimitive
import tachiyomi.core.metadata.comicinfo.COMIC_INFO_FILE

/** Reads chapters of one account. */
internal class AccountChapters(private val accountId: Long, private val chapters: StoredChapters) {
    fun chapterInside(type: EntryType, chapter: TitleContent): ChapterInside? =
        chapters.chapterInside(accountId, type, chapter)

    fun titleInside(type: EntryType, chapter: TitleContent): TitleInside =
        chapters.titleInside(accountId, type, chapter)

    fun comicInfo(file: TitleContent): LocalTitleDetails? =
        file.sha256?.let { chapters.comicInfo(accountId, it) }
}

/**
 * What the apps would show of a title made of these [files] with a `details.json` that says [details]. [name] is that of
 * its folder, [added] are the files the chapters in [details] were listed without, and [before] is the title as the
 * account has it, null for a new one.
 */
internal class ArrangedTitle(
    name: String,
    val type: EntryType,
    private val files: Collection<TitleContent>,
    private val details: LocalTitleDetails,
    private val added: Set<String>,
    private val before: StoredLocalTitle?,
    private val insides: AccountChapters,
) {
    private val folder = TitleFolder(type, files.map { TitleFilePath(it.path, it.isPictureFolder) })
    private val filesByPath = files.associateBy { it.path }
    private val found = folder.foundChapters(name)

    /** The chapters by their files alone, in the order their names give, each with all that is shown of it. */
    val named: List<LocalTitleDetails.Chapter> = found.map(::describe)

    /** The chapters the details list, also those that aren't there, with the added ones in their places. */
    val listed: List<LocalTitleDetails.Chapter>? = details.chapters?.let(::listedWithAdded)?.map(::withTracks)

    private val chapters get() = listed ?: named

    val cover: String? = folder.pathOf(TitlePicture.COVER, details)
    val background: String? = folder.pathOf(TitlePicture.BACKGROUND, details)

    val firstChapter: TitleContent? = chapters.firstNotNullOfOrNull { filesByPath[it.file] }

    /** What the title's files say about it, without the first chapter's cover where the title has one of its own. */
    val inside: TitleInside by lazy {
        val comicInfo = filesByPath[COMIC_INFO_FILE].takeIf { type == EntryType.MANGA }
        // A device may have read what the server can't
        val known = before?.takeIf { it.startsWithSameChapter() && it.hasSameComicInfo(comicInfo) }
        val needsCover = cover == null && known?.coverPath != null
        val read = firstChapter?.takeIf { known == null || needsCover }?.let { insides.titleInside(type, it) }
        TitleInside(
            details = if (known != null) known.inside else comicInfo?.let(insides::comicInfo) ?: read?.details,
            cover = if (cover == null) read?.cover ?: known?.chapterCover else null,
        )
    }

    private fun StoredLocalTitle.startsWithSameChapter(): Boolean {
        val first = this.firstChapter ?: return false
        val now = this@ArrangedTitle.firstChapter ?: return false
        return first.path == now.path && first.content.value.file.sha256 == now.sha256
    }

    private fun StoredLocalTitle.hasSameComicInfo(comicInfo: TitleContent?): Boolean =
        type != EntryType.MANGA || file(COMIC_INFO_FILE)?.file?.sha256 == comicInfo?.sha256

    val unplaced: List<UnplacedFile> by lazy {
        val placed = HashSet<String>()
        placed += LocalTitleDetailsFile.NAME
        if (type == EntryType.MANGA) placed += COMIC_INFO_FILE
        listOfNotNull(cover, background).let(placed::addAll)
        chapters.forEach { chapter ->
            placed += chapter.file
            chapter.preview?.let(placed::add)
            (chapter.subtitles.orEmpty() + chapter.audio.orEmpty()).mapTo(placed) { it.file }
        }
        files.filter { it.path !in placed && it.path.split('/').none(::isHiddenFile) }
            .map { UnplacedFile(it.path, kindOf(it)) }
            .sortedBy { it.path }
    }

    private fun kindOf(file: TitleContent): UnplacedFile.Kind = when {
        file.isPictureFolder || isChapterFile(type, file.path) -> UnplacedFile.Kind.CHAPTER
        isPictureFile(file.path) -> UnplacedFile.Kind.PICTURE
        type != EntryType.ANIME -> UnplacedFile.Kind.OTHER
        isSubtitleFile(file.path) -> UnplacedFile.Kind.SUBTITLES
        isAudioFile(file.path) -> UnplacedFile.Kind.AUDIO
        else -> UnplacedFile.Kind.OTHER
    }

    fun isFolder(path: String): Boolean = filesByPath[path]?.isPictureFolder == true

    /** The subtitles the episode in the file [video] has by their names alone. */
    fun namedSubtitles(video: String) = namedTracks(video, ::isSubtitleFile)

    fun namedAudio(video: String) = namedTracks(video, ::isAudioFile)

    private fun namedTracks(video: String, isTrack: (String) -> Boolean): List<LocalTitleDetails.Track> =
        if (type != EntryType.ANIME) {
            emptyList()
        } else {
            folder.tracksOf(video, isTrack)
                .map { LocalTitleDetails.Track(it.file.path, it.label.language, it.label.name) }
        }

    /** What the apps show of a chapter that is found by its name. */
    private fun describe(chapter: FoundChapter<*>): LocalTitleDetails.Chapter {
        val inside = insideOf(chapter.path)
        return withTracks(
            LocalTitleDetails.Chapter(
                file = chapter.path,
                name = inside?.name ?: chapter.name,
                number = (inside?.number ?: chapter.number)?.let(::JsonPrimitive),
                group = chapter.group ?: inside?.group?.let { key -> chapterVolume(key)?.let { "Volume $it" } ?: key },
                date = inside?.date?.let(::dateOf),
            ),
        )
    }

    private fun insideOf(path: String): ChapterInside? {
        val file = filesByPath.getValue(path)
        val known = before?.file(path)?.takeIf { it.file.sha256 == file.sha256 }
        return if (known == null) insides.chapterInside(type, file) else known.inside?.let(ChapterInside::of)
    }

    private fun withTracks(chapter: LocalTitleDetails.Chapter) = chapter.copy(
        subtitles = withAdded(chapter.subtitles, namedSubtitles(chapter.file)),
        audio = withAdded(chapter.audio, namedAudio(chapter.file)),
    )

    /** The [listed] tracks and those that came since with the video's name, or else all with its name. */
    private fun withAdded(
        listed: List<LocalTitleDetails.Track>?,
        named: List<LocalTitleDetails.Track>,
    ): List<LocalTitleDetails.Track> {
        if (listed == null) return named
        val paths = listed.mapTo(HashSet()) { it.file }
        return listed + named.filter { it.file in added && it.file !in paths }
    }

    /** The [listed] chapters with each that came since after the one its name follows. */
    private fun listedWithAdded(listed: List<LocalTitleDetails.Chapter>): List<LocalTitleDetails.Chapter> {
        val chapters = listed.toMutableList()
        val before = HashSet<String>()
        named.forEach { chapter ->
            if (chapter.file in added && chapters.none { it.file == chapter.file }) {
                // Before the first one that is there already, when its name comes before all of theirs
                chapters.add(chapters.indexOfLast { it.file in before } + 1, chapter)
            }
            before += chapter.file
        }
        return chapters
    }

    /**
     * The day of an [instant] a chapter names. Days are kept as their start where the file was read, which isn't known
     * here; anything else is a time of day, which is taken as it is.
     */
    private fun dateOf(instant: Long): LocalDate {
        val isStartOfDay = instant % ZONE_STEP_MILLIS == 0L
        val sameDay = if (isStartOfDay) instant + EARLIEST_ZONE_MILLIS else instant
        return LocalDate.fromEpochDays(Math.floorDiv(sameDay, DAY_MILLIS).toInt())
    }

    private companion object {
        /** What time zones differ by. */
        const val ZONE_STEP_MILLIS = 15L * 60 * 1000

        /** How long before UTC a day starts in New Zealand's islands. This much later it is still that day in Hawaii. */
        const val EARLIEST_ZONE_MILLIS = 55 * ZONE_STEP_MILLIS
        const val DAY_MILLIS = 24L * 60 * 60 * 1000
    }
}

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
 * its folder, and [before] is the title as the account has it, null for a new one.
 */
internal class ArrangedTitle(
    name: String,
    val type: EntryType,
    private val files: Collection<TitleContent>,
    val details: LocalTitleDetails,
    val before: StoredLocalTitle?,
    private val insides: AccountChapters,
) {
    private val folder = TitleFolder(type, files.map { TitleFilePath(it.path, it.isPictureFolder) })
    private val filesByPath = files.associateBy { it.path }
    private val found = folder.foundChapters(name)

    /** What the details leave out: of details that list everything there is, each file they don't show for its name. */
    val leftOut: List<String> = details.leftOut ?: filesNotListed()

    /** The chapters by their files alone, in the order their names give, each with all that is shown of it. */
    val named: List<LocalTitleDetails.Chapter> = leftOut.toSet().let { leftOut ->
        found.filterNot { it.path in leftOut }.map(::describe)
    }

    /** The chapters the details list, also those that aren't there, with those that are shown beside them. */
    val listed: List<LocalTitleDetails.Chapter>? = details.chapters?.let { chapters ->
        val listed = chapters.associateBy { it.file }
        val others by lazy { named.associateBy { it.file } }
        folder.chapterPaths(details).map { path -> listed[path]?.let(::withTracks) ?: others.getValue(path) }.toList()
    }

    private val chapters get() = listed ?: named

    /** How many chapters there are the files of. */
    val chapterCount: Int get() = chapters.count { it.file in filesByPath }

    val cover: String? = folder.pathOf(TitlePicture.COVER, details)
    val background: String? = folder.pathOf(TitlePicture.BACKGROUND, details)

    val firstChapter: TitleContent? = chapters.firstNotNullOfOrNull { filesByPath[it.file] }

    private val comicInfo = filesByPath[COMIC_INFO_FILE].takeIf { type == EntryType.MANGA }

    /** The title as it was where its files still say the same about it. A device may have read what the server can't. */
    private val known = before?.takeIf { it.startsWithSameChapter() && it.hasSameComicInfo(comicInfo) }

    /** What the title's files say about it, without the first chapter's cover where the title has one of its own. */
    val inside: TitleInside by lazy {
        val needsCover = cover == null && known?.coverPath != null
        val read = firstChapter?.takeIf { known == null || needsCover }?.let { insides.titleInside(type, it) }
        TitleInside(
            details = if (known != null) known.inside else comicInfo?.let(insides::comicInfo) ?: read?.details,
            cover = if (cover == null) read?.cover ?: known?.chapterCover else null,
        )
    }

    /** What [inside] says as the account is to keep it: what a newer app wrote stays, though this can't read all of it. */
    val insideText: String?
        get() = if (known != null) known.insideText else inside.details?.let(LocalTitleDetailsFile::write)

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

    /** The subtitles the episode in the file [video] has when the details list none for it. */
    fun namedSubtitles(video: String) = shownTracks(listed = null, video, ::isSubtitleFile)

    fun namedAudio(video: String) = shownTracks(listed = null, video, ::isAudioFile)

    /** The [listed] tracks of the episode in the file [video], and those shown beside them for their names. */
    private fun shownTracks(
        listed: List<LocalTitleDetails.Track>?,
        video: String,
        isTrack: (String) -> Boolean,
    ): List<LocalTitleDetails.Track> {
        val named = namedTracks(video, isTrack).associateBy { it.file }
        val shown = details.shownBeside(listed?.map { it.file }, named.keys.asSequence())
        return listed.orEmpty() + shown.map(named::getValue)
    }

    private fun filesNotListed(): List<String> {
        val chapters = details.chapters ?: return emptyList()
        val listed = chapters.mapTo(HashSet()) { it.file }
        val tracks = chapters.flatMap { chapter ->
            tracksNotListed(chapter.subtitles, chapter.file, ::isSubtitleFile) +
                tracksNotListed(chapter.audio, chapter.file, ::isAudioFile)
        }
        return found.map { it.path }.filterNot { it in listed } + tracks
    }

    private fun tracksNotListed(
        listed: List<LocalTitleDetails.Track>?,
        video: String,
        isTrack: (String) -> Boolean,
    ): List<String> {
        if (listed == null) return emptyList()
        return namedTracks(video, isTrack).map { it.file } - listed.mapTo(HashSet()) { it.file }
    }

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
        subtitles = shownTracks(chapter.subtitles, chapter.file, ::isSubtitleFile),
        audio = shownTracks(chapter.audio, chapter.file, ::isAudioFile),
    )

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

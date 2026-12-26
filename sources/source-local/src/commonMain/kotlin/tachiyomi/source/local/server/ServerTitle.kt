package tachiyomi.source.local.server

import app.katari.localtitle.chapter.ChapterInside
import app.katari.localtitle.details.LocalTitleDetails
import app.katari.localtitle.file.TitleFilePath
import app.katari.localtitle.file.TitleFileTree
import eu.kanade.tachiyomi.source.entry.EntryType

/** A title of the local source: the same on every device whose folder for it has the same name. */
data class LocalTitleKey(
    val type: EntryType,
    /** The name of its folder, which is its entries' url. */
    val folder: String,
)

/** A title on the server, by its [files] alone; [keptBy] is null while this device has only those that were asked for. */
class ListedServerTitle(val key: LocalTitleKey, val files: List<ServerTitleFile>, val keptBy: KeptBy?)

/** What has this device keep all files of a title: they come without being asked for, and none makes room for others. */
enum class KeptBy {
    /** The person's choice for the title, which deleting its downloads ends. */
    TITLE,

    /** That for the whole device, whatever is done with one title. */
    DEVICE,
}

/** All the server has of a title. */
class ServerTitle(
    val files: List<ServerTitleFile>,
    /** The address of the cover taken out of the first chapter; null where the files have one of their own, or none. */
    val cover: String?,
    /** What the title's files say about it inside; null where they say nothing. */
    val inside: LocalTitleDetails?,
    /** The text of its `details.json`; null where it has none. */
    val details: String?,
    /** Whether this device last found files in the title's folder that the server doesn't have. */
    val lacksFilesOfHere: Boolean,
) {
    private val byPath = files.associateBy { it.path }

    internal val folder: TitleFileTree = TitleFileTree.of(files.map { TitleFilePath(it.path, it.isPictureFolder) })

    operator fun get(path: String): ServerTitleFile? = byPath[path]
}

/** A file of a title, or the folder of pictures that is a comic's chapter. */
data class ServerTitleFile(
    /** Where it lies in the title's folder, with `/` between folders. */
    val path: String,
    val isPictureFolder: Boolean,
    /** In bytes, as it travels. */
    val size: Long,
    /** In epoch milliseconds, on the device it came from. */
    val modifiedAt: Long,
    /** When this device first heard of it, in epoch milliseconds. */
    val heardAt: Long,
    /** What a chapter says about itself inside, as [ChapterInside] in JSON; null where it says nothing. */
    private val insideText: String?,
    /** Where [ServerTitles.client] loads it from. */
    val address: String,
    /**
     * The name of the device that is still sending it, blank where that isn't known; null once the server has it.
     */
    val sender: String?,
    /** What was downloaded of it to this device; null where nothing was. */
    val download: DownloadedFile?,
    /** Whether this device has another file at the same place, which neither of the two replaces. */
    val differsHere: Boolean,
) {
    /** Lists of titles hold thousands of files, and hardly any asks this of them. */
    val inside: ChapterInside? get() = insideText?.let(ChapterInside::of)
}

/** A file as it was put in a title's folder, by which one the person changed since is told apart. */
data class DownloadedFile(
    /** In bytes; of a folder, all its files together. */
    val size: Long,
    /** In epoch milliseconds; of a folder, when the latest of its files or the folder itself changed. */
    val modifiedAt: Long,
)

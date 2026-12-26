package tachiyomi.source.local.title

import app.katari.localtitle.details.LocalTitleDetails
import tachiyomi.core.common.storage.StorageFile
import java.io.File

/** Everything in a title's folder that belongs to the title. */
class LocalTitleFolder(
    val files: List<LocalTitleFile>,
    /** The paths of the files that are its chapters. */
    val chapters: Set<String>,
    /** What its `details.json` says; null where it has none. */
    val details: LocalTitleDetails?,
)

/** A file of a title, or the folder of pictures that is a comic's chapter. */
class LocalTitleFile(
    val file: StorageFile,
    /** Where it lies in the title's folder, with `/` between folders. */
    val path: String,
    val isPictureFolder: Boolean,
    /** In bytes; of a folder, all its files together. */
    val size: Long,
    /** In epoch milliseconds; of a folder, when the latest of its files or the folder itself changed. */
    val modifiedAt: Long,
)

/** What a title's files say about it inside, and the [cover] taken out of its first chapter where it has no picture. */
class LocalTitleInside(val details: LocalTitleDetails?, val cover: File?)

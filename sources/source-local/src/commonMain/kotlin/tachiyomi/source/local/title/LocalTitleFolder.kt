package tachiyomi.source.local.title

import app.katari.localtitle.details.LocalTitleDetails
import java.io.File

/** Everything in a title's folder that belongs to the title. */
class LocalTitleFolder(
    val files: List<LocalTitleFile>,
    /** The paths of the files that are its chapters. */
    val chapters: Set<String>,
    /** What its `details.json` says; null where it has none. */
    val details: LocalTitleDetails?,
)

/** What a title's files say about it inside, and the [cover] taken out of its first chapter where it has no picture. */
class LocalTitleInside(val details: LocalTitleDetails?, val cover: File?)

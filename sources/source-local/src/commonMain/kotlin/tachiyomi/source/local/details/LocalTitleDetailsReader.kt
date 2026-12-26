package tachiyomi.source.local.details

import app.katari.core.platform.PlatformContext
import app.katari.localtitle.details.LocalTitleDetails
import app.katari.localtitle.details.LocalTitleDetailsFile
import app.katari.localtitle.details.UnknownDetailsFieldException
import app.katari.localtitle.details.UnreadableDetailsException
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.stringResource
import tachiyomi.source.local.title.LocalTitle
import tachiyomi.source.local.title.PlacedTitleFile
import tachiyomi.source.local.title.isPicture

/**
 * Reads titles' `details.json` files. A file that can't be read, or lists what can't be used, fails with what is wrong
 * in it rather than counting as none, which would list the chapters by the files' names instead.
 */
@Inject
@SingleIn(AppScope::class)
class LocalTitleDetailsReader(
    private val context: PlatformContext,
) {
    /** What the `details.json` of [title] says, null where it has none. */
    internal fun read(title: LocalTitle): LocalTitleDetails? {
        val here = title.filesHere.find { it.name == LocalTitleDetailsFile.NAME }
        val there = title.server?.details
        val text = when {
            here == null -> there
            there != null && title.folder.find(LocalTitleDetailsFile.NAME)?.let(title::isDownload) == true -> there
            else -> here.openInputStream().use { it.readBytes().decodeToString() }
        }
        return text?.let(::parse)
    }

    private fun parse(text: String): LocalTitleDetails = try {
        LocalTitleDetailsFile.read(text)
    } catch (e: UnreadableDetailsException) {
        throw Exception(context.stringResource(MR.strings.local_details_unreadable, e.problem), e)
    } catch (e: UnknownDetailsFieldException) {
        throw Exception(context.stringResource(MR.strings.local_details_unknown_field, e.field), e)
    }

    /** The file listed at [path] in the folder of [title], null where it is missing. */
    internal fun findListed(
        title: LocalTitle,
        path: String,
        isExpected: (PlacedTitleFile) -> Boolean,
    ): PlacedTitleFile? {
        val file = try {
            title.folder.find(path)
        } catch (e: IllegalArgumentException) {
            throw wrongFile(path, e)
        } ?: return null
        if (!isExpected(file)) throw wrongFile(path)
        return file
    }

    /** The picture listed at [path], as [findListed] finds it. */
    internal fun findPicture(title: LocalTitle, path: String): PlacedTitleFile? =
        findListed(title, path, PlacedTitleFile::isPicture)

    private fun wrongFile(path: String, cause: Throwable? = null) =
        Exception(context.stringResource(MR.strings.local_details_wrong_file, path), cause)
}

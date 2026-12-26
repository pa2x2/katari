package tachiyomi.source.local.details

import app.katari.core.image.decode.isImageFile
import app.katari.core.platform.PlatformContext
import app.katari.localtitle.details.LocalTitleDetails
import app.katari.localtitle.details.LocalTitleDetailsFile
import app.katari.localtitle.details.UnknownDetailsFieldException
import app.katari.localtitle.details.UnreadableDetailsException
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.stringResource
import tachiyomi.source.local.io.LocalSourceFileSystem

/**
 * Reads titles' `details.json` files. A file that can't be read, or lists what can't be used, fails with what is wrong
 * in it rather than counting as none, which would list the chapters by the files' names instead.
 */
@Inject
@SingleIn(AppScope::class)
class LocalTitleDetailsReader(
    private val fileSystem: LocalSourceFileSystem,
    private val context: PlatformContext,
) {
    /** The details in the title's [directory], null where it has none. */
    internal fun read(
        directory: StorageFile,
    ): LocalTitleDetails? = directory.findFile(LocalTitleDetailsFile.NAME)?.let(::readFile)

    /** The details among the [files] of a title's folder, null where it has none. */
    internal fun read(files: List<StorageFile>): LocalTitleDetails? =
        files.find { it.name == LocalTitleDetailsFile.NAME }?.let(::readFile)

    private fun readFile(file: StorageFile): LocalTitleDetails = try {
        LocalTitleDetailsFile.read(file.openInputStream().use { it.readBytes().decodeToString() })
    } catch (e: UnreadableDetailsException) {
        throw Exception(context.stringResource(MR.strings.local_details_unreadable, e.problem), e)
    } catch (e: UnknownDetailsFieldException) {
        throw Exception(context.stringResource(MR.strings.local_details_unknown_field, e.field), e)
    }

    /** The file listed at [path] in the title's [directory], null where it is missing. */
    internal fun findListed(
        directory: StorageFile,
        path: String,
        isExpected: (StorageFile) -> Boolean,
    ): StorageFile? {
        val file = try {
            fileSystem.findFile(directory, path)
        } catch (e: IllegalArgumentException) {
            throw wrongFile(path, e)
        } ?: return null
        if (!isExpected(file)) throw wrongFile(path)
        return file
    }

    /** The picture listed at [path], as [findListed] finds it. */
    internal fun findPicture(directory: StorageFile, path: String): StorageFile? =
        findListed(directory, path) { file -> file.isFile && isImageFile(file.name) { file.openInputStream() } }

    private fun wrongFile(path: String, cause: Throwable? = null) =
        Exception(context.stringResource(MR.strings.local_details_wrong_file, path), cause)
}

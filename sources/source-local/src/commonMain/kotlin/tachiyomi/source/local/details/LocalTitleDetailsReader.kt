package tachiyomi.source.local.details

import app.katari.core.image.decode.isImageFile
import app.katari.core.platform.PlatformContext
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.CompositeDecoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.stringResource
import tachiyomi.source.local.io.LocalSourceFileSystem

private const val DETAILS_FILE = "details.json"

/** Aniyomi's template explains its values in fields named this way. */
private const val NOTE_PREFIX = "_"

/**
 * Reads titles' `details.json` files. A file that can't be read, or lists what can't be used, fails with what is wrong
 * in it rather than counting as none, which would list the chapters by the files' names instead.
 */
@Inject
@SingleIn(AppScope::class)
class LocalTitleDetailsReader(
    private val fileSystem: LocalSourceFileSystem,
    private val context: PlatformContext,
    private val json: Json,
) {
    /** The details in the title's [directory], null where it has none. */
    internal fun read(directory: StorageFile): LocalTitleDetails? = directory.findFile(DETAILS_FILE)?.let(::readFile)

    /** The details among the [files] of a title's folder, null where it has none. */
    internal fun read(files: List<StorageFile>): LocalTitleDetails? =
        files.find { it.name == DETAILS_FILE }?.let(::readFile)

    private fun readFile(file: StorageFile): LocalTitleDetails {
        val written = file.openInputStream().use { it.readBytes().decodeToString() }
        val details = try {
            json.decodeFromString<LocalTitleDetails>(written)
        } catch (e: IllegalArgumentException) {
            // The first line names the place; the rest repeats the file
            val problem = e.message.orEmpty().lineSequence().first()
            throw Exception(context.stringResource(MR.strings.local_details_unreadable, problem), e)
        }
        // A misspelt field would otherwise do nothing and not say so
        unknownField(json.parseToJsonElement(written), LocalTitleDetails.serializer().descriptor)?.let {
            throw Exception(context.stringResource(MR.strings.local_details_unknown_field, it))
        }
        return details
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

/** Where [written] first has a field that [expected] doesn't, such as `chapters[1].nmae`; null when it has none. */
private fun unknownField(written: JsonElement, expected: SerialDescriptor, place: String = ""): String? =
    when (written) {
        is JsonObject -> written.filterKeys { !it.startsWith(NOTE_PREFIX) }.firstNotNullOfOrNull { (name, value) ->
            val field = if (place.isEmpty()) name else "$place.$name"
            val index = expected.getElementIndex(name)
            if (index == CompositeDecoder.UNKNOWN_NAME) {
                field
            } else {
                unknownField(value, expected.getElementDescriptor(index), field)
            }
        }
        is JsonArray -> written.withIndex().firstNotNullOfOrNull { (index, value) ->
            unknownField(value, expected.getElementDescriptor(0), "$place[$index]")
        }
        is JsonPrimitive -> null
    }

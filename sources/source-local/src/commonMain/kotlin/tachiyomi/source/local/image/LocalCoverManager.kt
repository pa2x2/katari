package tachiyomi.source.local.image

import app.katari.localtitle.LocalTitleKey
import app.katari.localtitle.details.LocalTitleDetails
import app.katari.localtitle.details.TitlePicture
import app.katari.localtitle.file.isHiddenFile
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.core.common.storage.openOutputStream
import tachiyomi.source.local.details.LocalTitleDetailsReader
import tachiyomi.source.local.io.LocalSourceFileSystem
import tachiyomi.source.local.server.ServerTitles
import tachiyomi.source.local.title.LocalTitle
import tachiyomi.source.local.title.PlacedTitleFile
import java.io.InputStream

private const val DEFAULT_COVER_NAME = "cover.jpg"

/** The pictures of a title: those its `details.json` lists, or else the ones in its folder named for what they are. */
@Inject
@SingleIn(AppScope::class)
class LocalCoverManager(
    private val fileSystem: LocalSourceFileSystem,
    private val detailsReader: LocalTitleDetailsReader,
    private val server: ServerTitles,
) {
    internal fun findCover(title: LocalTitle, details: LocalTitleDetails?) = find(title, details, TitlePicture.COVER)

    /** The wide picture shown behind the title's details. */
    internal fun findBackground(title: LocalTitle, details: LocalTitleDetails?) =
        find(title, details, TitlePicture.BACKGROUND)

    private fun find(title: LocalTitle, details: LocalTitleDetails?, picture: TitlePicture): PlacedTitleFile? =
        picture.listedIn(details)?.let { detailsReader.findPicture(title, it) } ?: title.pictureNamedFor(picture)

    /** Saves [inputStream] as the cover of the title of [type] at [url], in place of the one it has. */
    suspend fun update(type: EntryType, url: String, inputStream: InputStream) {
        inputStream.use { input ->
            val key = LocalTitleKey(type, url)
            val onServer = server.find(key)
            val before = LocalTitle(fileSystem.getTitleDirectory(type, url), onServer)
            val details = detailsReader.read(before)
            check(type != EntryType.MANGA || details?.coverIsPage != true) { "The cover of $url is a chapter's page" }
            val cover = findCover(before, details)
            // The other devices take the new one for a change of this file only where it was here before
            if (cover != null && cover.stored == null) before.onServer(cover)?.let { server.download(key, it) {} }
            val directory = fileSystem.getTitleDirectory(type, url)
                ?: onServer?.let { fileSystem.createTitleDirectory(type, url) }
                ?: return
            val target =
                cover?.let { it.stored?.file ?: it.serverPath?.let { path -> fileSystem.findFile(directory, path) } }
                    ?: directory.createFile(DEFAULT_COVER_NAME)!!
            target.openOutputStream().use { val _ = input.copyTo(it) }
            server.lookAgain(key)
        }
    }

    /** Whether the listed cover is in a folder that is a comic's chapter, whose page would be lost. */
    private val LocalTitleDetails.coverIsPage: Boolean
        get() {
            val folder = cover?.substringBeforeLast('/', "")?.ifEmpty { null } ?: return false
            val listed = chapters?.map { it.file }
            val isFound = folder.split('/').none(::isHiddenFile) && shownBeside(listed, sequenceOf(folder)).any()
            return isFound || folder in listed.orEmpty()
        }
}

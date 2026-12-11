package app.katari.sync.host

import app.katari.entry.interactions.player.AddedSubtitleFiles
import app.katari.entry.interactions.reader.settings.BookDocumentReaderFont
import app.katari.entry.interactions.reader.settings.BookDocumentReaderFontLibrary
import app.katari.sync.client.file.local.FileOwner
import app.katari.sync.client.file.local.LocalFileStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.cache.CoverCache
import java.io.File

/**
 * The files sync carries where the app keeps them: custom covers in the cover cache, fonts in the font library, added
 * subtitles with the player.
 */
@Inject
@ContributesBinding(AppScope::class)
class AppLocalFileStore(
    private val coverCache: CoverCache,
    private val fonts: BookDocumentReaderFontLibrary,
    private val subtitles: AddedSubtitleFiles,
) : LocalFileStore {
    override fun file(owner: FileOwner): File? = when (owner) {
        is FileOwner.CustomCover -> coverCache.getCustomCoverFile(owner.entryId).takeIf { it.isFile }
        is FileOwner.Font -> fonts.file(owner.profileId, owner.font)
        is FileOwner.AddedSubtitle -> subtitles.file(owner.subtitleId)
    }

    override fun put(owner: FileOwner, source: File) {
        when (owner) {
            is FileOwner.CustomCover -> source.inputStream().use { input ->
                coverCache.replaceCustomCover(owner.entryId, input, temporarySuffix = "sync")
            }
            is FileOwner.Font -> fonts.place(owner.profileId, owner.font, source)
            is FileOwner.AddedSubtitle -> subtitles.put(owner.subtitleId, source)
        }
    }

    override fun remove(owner: FileOwner) {
        when (owner) {
            is FileOwner.CustomCover -> coverCache.deleteCustomCover(owner.entryId)
            is FileOwner.Font -> fonts.delete(owner.profileId, owner.font)
            is FileOwner.AddedSubtitle -> subtitles.remove(owner.subtitleId)
        }
    }

    override fun fonts(profileId: Long): List<String> = fonts.importedFonts(profileId).map { it.fileName }

    override fun watch(onChange: (FileOwner) -> Unit): AutoCloseable {
        val covers = coverCache.watchCustomCovers { onChange(FileOwner.CustomCover(it)) }
        val imported = fonts.watch { profileId, font -> onChange(FileOwner.Font(profileId, font.fileName)) }
        val added = subtitles.watch { onChange(FileOwner.AddedSubtitle(it)) }
        return AutoCloseable {
            covers.close()
            imported.close()
            added.close()
        }
    }

    private val FileOwner.Font.font: BookDocumentReaderFont.Imported
        get() = BookDocumentReaderFont.Imported(fileName)
}

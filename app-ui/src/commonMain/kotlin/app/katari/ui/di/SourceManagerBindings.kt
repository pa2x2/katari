package app.katari.ui.di

import app.katari.core.archive.ArchiveOpener
import app.katari.core.metro.AppCoroutineScope
import app.katari.core.pdf.PdfOpener
import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.download.EntryDownloadMaintenanceFeature
import app.katari.entry.interactions.presentation.EntryTypePresentationFeature
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.extension.ExtensionManager
import eu.kanade.tachiyomi.source.DefaultSourceManager
import kotlinx.coroutines.CoroutineScope
import nl.adaptivity.xmlutil.serialization.XML
import tachiyomi.domain.source.identity.SourceIdentityRepository
import tachiyomi.domain.source.repository.StubSourceRepository
import tachiyomi.i18n.platform.stringResource
import tachiyomi.source.local.LocalSource
import tachiyomi.source.local.details.LocalTitleDetailsReader
import tachiyomi.source.local.download.LocalChapterFiles
import tachiyomi.source.local.image.LocalChapterCovers
import tachiyomi.source.local.image.LocalCoverManager
import tachiyomi.source.local.io.LocalSourceFileSystem
import tachiyomi.source.local.server.LocalTitlePlaces
import tachiyomi.source.local.server.ServerTitles
import tachiyomi.source.local.title.LocalTitleFolders

/** The sources the app has: those of its extensions and the local source, whose folders sync reads as well. */
@ContributesTo(AppScope::class)
@BindingContainer
object SourceManagerBindings {
    @Provides
    @SingleIn(AppScope::class)
    fun defaultSourceManager(
        extensionManager: ExtensionManager,
        sourceRepository: StubSourceRepository,
        sourceIdentities: SourceIdentityRepository,
        @AppCoroutineScope scope: CoroutineScope,
        downloadMaintenance: Lazy<EntryDownloadMaintenanceFeature>,
        localSource: Lazy<LocalSource>,
    ): DefaultSourceManager = DefaultSourceManager(
        extensionManager = extensionManager,
        sourceRepository = sourceRepository,
        sourceIdentities = sourceIdentities,
        scope = scope,
        downloadMaintenance = downloadMaintenance,
        localSource = localSource,
    )

    @Provides
    @SingleIn(AppScope::class)
    fun localSource(
        context: PlatformContext,
        fileSystem: LocalSourceFileSystem,
        serverTitles: ServerTitles,
        places: LocalTitlePlaces,
        coverManager: LocalCoverManager,
        chapterCovers: LocalChapterCovers,
        archives: ArchiveOpener,
        pdfs: PdfOpener,
        detailsReader: LocalTitleDetailsReader,
        xml: XML,
        typePresentation: Lazy<EntryTypePresentationFeature>,
    ): LocalSource = LocalSource(
        fileSystem = fileSystem,
        server = serverTitles,
        places = places,
        coverManager = coverManager,
        chapterCovers = chapterCovers,
        archives = archives,
        pdfs = pdfs,
        detailsReader = detailsReader,
        xml = xml,
        localize = { context.stringResource(it) },
        typeName = { typePresentation.value.presentation(it).presentation.displayNameLabel },
    )

    @Provides
    fun localTitleFolders(source: LocalSource): LocalTitleFolders = source

    @Provides
    fun localChapterFiles(source: LocalSource): LocalChapterFiles = source
}

package app.katari.desktop.di

import app.katari.core.archive.ArchiveOpener
import app.katari.core.metro.AppCoroutineScope
import app.katari.core.pdf.PdfOpener
import app.katari.desktop.source.InProcessChapterListWalkScheduler
import app.katari.desktop.work.ResumableWork
import app.katari.entry.interactions.download.EntryDownloadMaintenanceFeature
import app.katari.entry.interactions.presentation.EntryTypePresentationFeature
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.extension.ExtensionManager
import eu.kanade.tachiyomi.source.DefaultSourceManager
import kotlinx.coroutines.CoroutineScope
import nl.adaptivity.xmlutil.serialization.XML
import tachiyomi.domain.entry.service.ChapterListWalkScheduler
import tachiyomi.domain.source.identity.SourceIdentityRepository
import tachiyomi.domain.source.repository.StubSourceRepository
import tachiyomi.i18n.localized.stringResource
import tachiyomi.source.local.LocalSource
import tachiyomi.source.local.details.LocalTitleDetailsReader
import tachiyomi.source.local.image.LocalChapterCovers
import tachiyomi.source.local.image.LocalCoverManager
import tachiyomi.source.local.io.LocalSourceFileSystem

@BindingContainer
interface SourceBindings {
    @Binds
    val InProcessChapterListWalkScheduler.chapterListWalkScheduler: ChapterListWalkScheduler

    @Binds
    @IntoSet
    val InProcessChapterListWalkScheduler.resumableChapterListWalks: ResumableWork

    companion object {
        @Provides
        @SingleIn(AppScope::class)
        fun defaultSourceManager(
            extensionManager: ExtensionManager,
            sourceRepository: StubSourceRepository,
            sourceIdentities: SourceIdentityRepository,
            @AppCoroutineScope scope: CoroutineScope,
            downloadMaintenance: Lazy<EntryDownloadMaintenanceFeature>,
            typePresentation: Lazy<EntryTypePresentationFeature>,
            localSourceFileSystem: Lazy<LocalSourceFileSystem>,
            localCoverManager: Lazy<LocalCoverManager>,
            localChapterCovers: Lazy<LocalChapterCovers>,
            archives: ArchiveOpener,
            pdfs: PdfOpener,
            localDetailsReader: Lazy<LocalTitleDetailsReader>,
            xml: XML,
        ): DefaultSourceManager = DefaultSourceManager(
            extensionManager = extensionManager,
            sourceRepository = sourceRepository,
            sourceIdentities = sourceIdentities,
            scope = scope,
            downloadMaintenance = downloadMaintenance,
            localSource = {
                LocalSource(
                    fileSystem = localSourceFileSystem.value,
                    coverManager = localCoverManager.value,
                    chapterCovers = localChapterCovers.value,
                    archives = archives,
                    pdfs = pdfs,
                    detailsReader = localDetailsReader.value,
                    xml = xml,
                    localize = ::stringResource,
                    typeName = { typePresentation.value.presentation(it).presentation.displayNameLabel },
                )
            },
        )
    }
}

package app.katari.desktop.di

import app.katari.core.archive.ArchiveOpener
import app.katari.core.archive.PathArchiveOpener
import app.katari.core.common.platform.DesktopOperatingSystem
import app.katari.core.common.platform.LinuxApi
import app.katari.core.pdf.PathPdfOpener
import app.katari.core.pdf.PdfOpener
import app.katari.core.platform.storage.AppPrivateDirectories
import app.katari.core.platform.storage.UserPicturesFolder
import app.katari.data.database.DatabaseFile
import app.katari.data.database.desktopDatabaseFile
import app.katari.desktop.storage.DesktopAppPrivateDirectories
import app.katari.desktop.storage.DesktopDirectories
import app.katari.desktop.storage.DesktopStorageFolderProvider
import app.katari.desktop.storage.DiskLabels
import app.katari.desktop.storage.UdevDiskLabels
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds
import dev.zacsweers.metro.Provides
import eu.kanade.tachiyomi.data.cache.CoverCacheDirectories
import eu.kanade.tachiyomi.data.cache.PrivateCoverCacheDirectories
import tachiyomi.core.common.storage.FolderProvider
import tachiyomi.core.common.storage.MediaScanner
import tachiyomi.core.common.storage.NoMediaScanner
import tachiyomi.core.common.storage.PathStorageFileResolver
import tachiyomi.core.common.storage.StorageFileResolver

@BindingContainer
interface StorageBindings {
    @Binds
    val DesktopAppPrivateDirectories.appPrivateDirectories: AppPrivateDirectories

    @Binds
    val DesktopStorageFolderProvider.folderProvider: FolderProvider

    @Binds
    val PrivateCoverCacheDirectories.coverCacheDirectories: CoverCacheDirectories

    companion object {
        @Provides
        fun databaseFile(directories: DesktopDirectories): DatabaseFile =
            desktopDatabaseFile(directories.database.toFile())

        @Provides
        fun storageFileResolver(): StorageFileResolver = PathStorageFileResolver()

        @Provides
        fun mediaScanner(): MediaScanner = NoMediaScanner

        @Provides
        fun archiveOpener(): ArchiveOpener = PathArchiveOpener

        @Provides
        fun pdfOpener(): PdfOpener = PathPdfOpener

        @Provides
        fun userPicturesFolder(directories: DesktopDirectories): UserPicturesFolder =
            UserPicturesFolder { directories.pictures }

        @Provides
        @OptIn(LinuxApi::class)
        internal fun diskLabels(operatingSystem: DesktopOperatingSystem): DiskLabels = when (operatingSystem) {
            DesktopOperatingSystem.LINUX -> UdevDiskLabels
        }
    }
}

package eu.kanade.tachiyomi.ui.entry

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.katari.core.platform.PlatformContext
import app.katari.core.platform.picture.ExportedPicture
import app.katari.core.platform.picture.PictureExport
import app.katari.core.platform.share.ShareSheet
import app.katari.presentation.kit.feedback.SnackbarDuration
import app.katari.presentation.kit.feedback.SnackbarHostState
import app.katari.ui.di.AppUiScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import eu.kanade.domain.entry.model.hasCustomCover
import eu.kanade.presentation.entry.components.EntryCoverPage
import eu.kanade.tachiyomi.data.cache.CoverCache
import eu.kanade.tachiyomi.data.coil.SourceImage
import eu.kanade.tachiyomi.ui.entry.cover.CoverPictureFiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import logcat.LogPriority
import okio.buffer
import tachiyomi.core.common.storage.StorageFileResolver
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entry.interactor.GetEntry
import tachiyomi.domain.entry.interactor.UpdateEntry
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.asEntryCover
import tachiyomi.domain.source.identity.LOCAL_SOURCE_ID
import tachiyomi.domain.storage.DocumentUri
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.stringResource
import tachiyomi.source.local.image.LocalCoverManager
import kotlin.time.Duration.Companion.seconds

@AssistedInject
class EntryCoverViewModel(
    @Assisted private val entryId: Long,
    private val getEntry: GetEntry,
    private val pictureFiles: CoverPictureFiles,
    private val pictureExport: PictureExport,
    private val files: StorageFileResolver,
    private val localCoverManager: LocalCoverManager,
    private val coverCache: CoverCache,
    private val updateEntry: UpdateEntry,
    private val shareSheet: ShareSheet? = null,
) : ViewModel() {

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppUiScope::class)
    interface Factory : ManualViewModelAssistedFactory {
        fun create(entryId: Long): EntryCoverViewModel
    }

    val snackbarHostState = SnackbarHostState()

    val state: StateFlow<Entry?> = getEntry.subscribe(entryId)
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), null)

    val isSharingAvailable: Boolean
        get() = shareSheet != null

    /**
     * True where there is no pictures folder, so Save asks for the file to save to, named after [documentName], and
     * saves through [saveImageTo].
     */
    val savesToPickedDocument: Boolean
        get() = !pictureExport.offersSaving

    fun hasCustomCover(entry: Entry): Boolean = entry.hasCustomCover(coverCache)

    fun documentName(page: EntryCoverPage): String = "${imageOf(page)?.name ?: "cover"}.jpg"

    fun saveImage(context: PlatformContext, page: EntryCoverPage) {
        save(context, page) { picture -> pictureExport.save(picture, notifies = false) }
    }

    fun saveImageTo(context: PlatformContext, page: EntryCoverPage, document: DocumentUri) {
        save(context, page) { picture ->
            withIOContext {
                val file = checkNotNull(files.fromUri(document.value)) { "No storage opens the picked file" }
                picture.open().use { source -> file.sink().buffer().use { it.writeAll(source) } }
            }
        }
    }

    private fun save(context: PlatformContext, page: EntryCoverPage, write: suspend (ExportedPicture) -> Unit) {
        viewModelScope.launch {
            try {
                val image = checkNotNull(imageOf(page)) { "No $page to save" }
                write(image.exported())
                snackbarHostState.showSnackbar(
                    context.stringResource(
                        when (page) {
                            EntryCoverPage.Cover -> MR.strings.cover_saved
                            EntryCoverPage.Art -> MR.strings.picture_saved
                        },
                    ),
                    withDismissAction = true,
                )
            } catch (e: Throwable) {
                logcat(LogPriority.ERROR, e)
                snackbarHostState.showSnackbar(
                    context.stringResource(MR.strings.error_saving_picture),
                    withDismissAction = true,
                )
            }
        }
    }

    fun shareImage(context: PlatformContext, page: EntryCoverPage) {
        viewModelScope.launch {
            try {
                val image = checkNotNull(imageOf(page)) { "No $page to share" }
                shareSheet?.sharePicture(context, image.exported())
            } catch (e: Throwable) {
                logcat(LogPriority.ERROR, e)
                snackbarHostState.showSnackbar(
                    context.stringResource(MR.strings.error_sharing_picture),
                    withDismissAction = true,
                )
            }
        }
    }

    private suspend fun CoverImage.exported() = ExportedPicture(name, pictureFiles.jpeg(data))

    /** The cover or background art shown on [page], with the name a file of it is saved under. */
    private fun imageOf(page: EntryCoverPage): CoverImage? {
        val entry = state.value ?: return null
        return when (page) {
            EntryCoverPage.Cover -> CoverImage(entry.asEntryCover(), entry.title)
            EntryCoverPage.Art -> {
                val url = entry.backgroundUrl ?: return null
                CoverImage(SourceImage(entry.source, url), "${entry.title} (art)")
            }
        }
    }

    /**
     * Replaces the cover with the picked [document]: a local entry's own cover file, or a library entry's custom
     * one.
     */
    fun editCover(context: PlatformContext, document: DocumentUri) {
        val entry = state.value ?: return
        viewModelScope.launchIO {
            files.fromUri(document.value)?.source()?.buffer()?.inputStream()?.use {
                try {
                    if (entry.source == LOCAL_SOURCE_ID) {
                        localCoverManager.update(entry.type, entry.url, it)
                        val _ = updateEntry.awaitUpdateCoverLastModified(entry.id)
                    } else if (entry.favorite) {
                        coverCache.setCustomCoverToCache(entry, it)
                        val _ = updateEntry.awaitUpdateCoverLastModified(entry.id)
                    }
                    notifyCoverUpdated(context)
                } catch (e: Exception) {
                    notifyFailedCoverUpdate(context, e)
                }
            }
        }
    }

    fun deleteCustomCover(context: PlatformContext) {
        viewModelScope.launchIO {
            val deleted = try {
                val picture = coverCache.getCustomCoverFile(entryId).readBytes()
                coverCache.deleteCustomCover(entryId)
                val _ = updateEntry.awaitUpdateCoverLastModified(entryId)
                picture
            } catch (e: Exception) {
                notifyFailedCoverUpdate(context, e)
                return@launchIO
            }
            val undone = snackbarHostState.showSnackbar(
                context.stringResource(MR.strings.custom_cover_deleted),
                actionLabel = context.stringResource(MR.strings.action_undo),
                duration = SnackbarDuration.Long,
            )
            if (undone) restoreCustomCover(context, deleted)
        }
    }

    private suspend fun restoreCustomCover(context: PlatformContext, picture: ByteArray) {
        // One picked while Undo still showed stays
        if (coverCache.hasCustomCover(entryId)) return
        try {
            coverCache.setCustomCoverToCache(entryId, picture.inputStream())
            val _ = updateEntry.awaitUpdateCoverLastModified(entryId)
        } catch (e: Exception) {
            notifyFailedCoverUpdate(context, e)
        }
    }

    fun showAddToLibraryFirst(context: PlatformContext) {
        viewModelScope.launch {
            snackbarHostState.showSnackbar(
                context.stringResource(MR.strings.notification_first_add_to_library),
                withDismissAction = true,
            )
        }
    }

    fun showPickerFailed(context: PlatformContext) {
        viewModelScope.launch {
            snackbarHostState.showSnackbar(
                context.stringResource(MR.strings.file_picker_error),
                withDismissAction = true,
            )
        }
    }

    private fun notifyCoverUpdated(context: PlatformContext) {
        viewModelScope.launch {
            snackbarHostState.showSnackbar(
                context.stringResource(MR.strings.cover_updated),
                withDismissAction = true,
            )
        }
    }

    private fun notifyFailedCoverUpdate(context: PlatformContext, e: Throwable) {
        viewModelScope.launch {
            snackbarHostState.showSnackbar(
                context.stringResource(MR.strings.notification_cover_update_failed),
                withDismissAction = true,
            )
            logcat(LogPriority.ERROR, e)
        }
    }
}

private class CoverImage(val data: Any, val name: String)

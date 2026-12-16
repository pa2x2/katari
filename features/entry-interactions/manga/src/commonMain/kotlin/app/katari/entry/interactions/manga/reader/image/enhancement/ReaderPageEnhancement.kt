package app.katari.entry.interactions.manga.reader.image.enhancement

import app.katari.enhancement.api.EnhancementCatalog
import app.katari.enhancement.api.ImageEnhancementFeature
import app.katari.enhancement.api.preset.EnhancementPresetId
import app.katari.enhancement.api.result.KeptEnhancedImages
import app.katari.enhancement.api.user.UserUpscalers
import app.katari.enhancement.ui.preset.EnhancementPresetStatus
import app.katari.enhancement.ui.preset.observePresetStatus
import app.katari.enhancement.ui.status.ImageEnhancementHolds
import app.katari.entry.interactions.manga.reader.image.profile.DisplayProfile
import app.katari.entry.interactions.manga.reader.settings.MangaReaderSettingsBindings
import app.katari.model.artifacts.api.ModelArtifactStore
import app.katari.model.artifacts.api.download.ModelArtifactDownloadApproval
import eu.kanade.tachiyomi.ui.reader.model.ReaderChapter
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import eu.kanade.tachiyomi.ui.reader.viewer.current
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.launch
import tachiyomi.core.common.storage.StorageFileResolver
import java.util.concurrent.ConcurrentHashMap

/**
 * The reader's upscaling: what enhances pages under the open series' settings, where its models stand, and the
 * series whose models are missing, which the reader tells about once per series while the app runs. [kept] is a
 * chapter's pages enhanced ahead beside its download, which pages are read from before they are enhanced live. A
 * series whose model isn't on this device adds it from [files] through [userUpscalers].
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class ReaderPageEnhancement(
    val catalog: EnhancementCatalog,
    val feature: ImageEnhancementFeature,
    val userUpscalers: UserUpscalers,
    val files: StorageFileResolver,
    private val store: ModelArtifactStore,
    private val settings: StateFlow<MangaReaderSettingsBindings?>,
    private val kept: suspend (ReaderChapter) -> KeptEnhancedImages?,
    scope: CoroutineScope,
) {
    private val enhancing = MutableStateFlow(emptyList<ReaderPage>())
    private val shown = MutableStateFlow(emptyList<ReaderPage>())
    val holds = ImageEnhancementHolds(catalog)

    /**
     * The pages being enhanced now, from when they wait for their turn until their enhanced version is handed to the
     * viewer: the shown ones and those around them that the viewer lays out ahead. A page is listed once for each
     * enhancement of it under way, as a viewer relaying a page out starts the next before the last has stopped.
     */
    val enhancingPages: StateFlow<List<ReaderPage>> = enhancing

    /** Whether a page the viewer shows is being enhanced now. */
    val enhancingPage: StateFlow<Boolean> = combine(shown, enhancing) { shown, enhancing ->
        shown.any { it in enhancing }
    }.stateIn(scope, SharingStarted.Eagerly, false)

    private val seriesStatus = settings.filterNotNull().flatMapLatest { bindings ->
        val preset = bindings.pictureEnhancement.preset
        preset.state.map { it.effectiveValue }.distinctUntilChanged()
            .flatMapLatest { catalog.observePresetStatus(store, userUpscalers, it) }
            .map { SeriesStatus(preset.entryId, it) }
    }.shareIn(scope, SharingStarted.Eagerly, replay = 1)

    val status: StateFlow<EnhancementPresetStatus> = seriesStatus.map { it.status }
        .stateIn(scope, SharingStarted.Eagerly, EnhancementPresetStatus.Off)

    /** A series opened with models its upscaling still has to download, the first time it opens while the app runs. */
    val missingModels: Flow<EnhancementPresetStatus.Models> = settings.filterNotNull().flatMapLatest {
        seriesStatus.take(1)
    }
        .filter { (series, status) ->
            status is EnhancementPresetStatus.Models && status.toDownload.isNotEmpty() &&
                (series == null || announcedSeries.add(series))
        }
        .map { it.status }
        .filterIsInstance()

    /** Tells which pages the viewer shows: [page], and [facing] beside it in a spread. */
    fun onShown(page: ReaderPage, facing: ReaderPage?) {
        shown.value = listOfNotNull(page, facing)
    }

    /** What enhances [page] as it opens under the current settings, or null while upscaling is off. */
    fun enhancer(page: ReaderPage): PageEnhancer? =
        settings.value?.pictureEnhancement?.preset?.current?.takeIf(String::isNotEmpty)?.let {
            PageEnhancer(
                feature = feature,
                preset = EnhancementPresetId(it),
                displayProfile = DisplayProfile.bytes,
                page = page,
                enhancing = enhancing,
                onScreen = { page in shown.value },
                kept = { kept(page.chapter) },
                holds = holds,
            )
        }

    fun download(approvals: List<ModelArtifactDownloadApproval>) = approvals.forEach(store::download)

    init {
        // A hold is the upscaling's the series had, so another choice starts without it
        scope.launch { status.drop(1).collect { holds.clear() } }
    }

    private data class SeriesStatus(val series: Long?, val status: EnhancementPresetStatus)

    private companion object {
        // Series told about since the app started, so reopening one doesn't tell again until the next launch
        val announcedSeries: MutableSet<Long> = ConcurrentHashMap.newKeySet()
    }
}

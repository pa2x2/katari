package eu.kanade.tachiyomi.ui.queues

import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.components.TabbedScreen
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.ui.download.DownloadQueueViewModel
import eu.kanade.tachiyomi.ui.download.downloadQueueDownloadsTab
import eu.kanade.tachiyomi.ui.queues.chapterwork.ChapterWorkQueueViewModel
import eu.kanade.tachiyomi.ui.queues.chapterwork.chapterWorkQueueTab
import tachiyomi.i18n.*

/**
 * The download queue, and beside it a queue for each kind of background work on downloaded chapters. It opens on the
 * work whose kind has the id [chapterWorkKindId], or on the downloads.
 */
class QueuesScreen(private val chapterWorkKindId: String? = null) : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val downloads = metroViewModel<DownloadQueueViewModel>()
        val chapterWork = metroViewModel<ChapterWorkQueueViewModel>()
        val tabs = listOf(downloadQueueDownloadsTab(downloads)) + chapterWork.tabs.map { chapterWorkQueueTab(it) }
        TabbedScreen(
            titleRes = MR.strings.label_queues,
            tabs = tabs,
            state = rememberPagerState(
                // The downloads come first, also for a kind without a tab
                initialPage = chapterWork.tabs.indexOfFirst {
                    it.presentation.feature.kind.id == chapterWorkKindId
                } + 1,
            ) { tabs.size },
            navigateUp = navigator::pop,
            snackbarHostState = chapterWork.snackbarHostState,
        )
    }
}

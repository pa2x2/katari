package eu.kanade.presentation.more.settings.screen

import app.katari.core.platform.network.NetworkConnectivity
import app.katari.entry.interactions.download.EntryDownloadSettingsFeature
import eu.kanade.tachiyomi.ui.entry.chapterwork.ChapterWorkPresentation
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.download.service.DownloadPreferences

/** Graph entry points of the download settings. */
interface DownloadSettingsGraph {
    val getCategories: GetCategories
    val downloadPreferences: DownloadPreferences
    val entryDownloadSettingsFeature: EntryDownloadSettingsFeature
    val chapterWorkPresentations: Set<ChapterWorkPresentation>
    val networkConnectivity: NetworkConnectivity
}

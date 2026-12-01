package eu.kanade.tachiyomi.ui.stats.recap

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import app.katari.core.platform.currentPlatformContext
import app.katari.presentation.kit.feedback.EmptyReason
import app.katari.presentation.kit.feedback.EmptyScreen
import app.katari.presentation.kit.feedback.LoadingScreen
import app.katari.presentation.kit.feedback.ProblemContent
import app.katari.presentation.kit.feedback.rememberScreenMessages
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.theme.StoryPalette
import app.katari.ui.di.LocalAppUiGraph
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.icerock.moko.resources.StringResource
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import eu.kanade.presentation.more.stats.recap.components.rememberRecapFormats
import eu.kanade.presentation.more.stats.recap.story.RecapStoryPlayer
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.ui.stats.recap.period.StatisticsRecapPeriod
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** A recap of [period]: a story for years and months, the summary card alone for any other window. */
data class StatisticsRecapScreen(private val period: StatisticsRecapPeriod) : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val context = currentPlatformContext()
        val imageSharing = LocalAppUiGraph.current.imageSharing
        val messages = rememberScreenMessages()
        val viewModel = assistedMetroViewModel<StatisticsRecapViewModel, StatisticsRecapViewModel.Factory> {
            create(period)
        }
        val state by viewModel.state.collectAsState()
        val seeds by viewModel.coverSeeds.collectAsState()
        val title = recapPeriodTitle(period)
        val footer = "${stringResource(MR.strings.app_name)} · $title"

        when (val current = state) {
            StatisticsRecapViewModel.State.Loading -> LoadingScreen()
            StatisticsRecapViewModel.State.Failed -> RecapMessage {
                ProblemContent(
                    message = stringResource(MR.strings.statistics_could_not_load_activity),
                    actions = emptyList(),
                    modifier = it,
                )
            }
            StatisticsRecapViewModel.State.Empty -> RecapMessage {
                EmptyScreen(MR.strings.statistics_empty_period, it, reason = EmptyReason.NothingRecent)
            }
            is StatisticsRecapViewModel.State.Success -> {
                val story = current.story
                val palettes = remember(seeds) { mutableMapOf<Int, StoryPalette>() }
                val themePalette = StoryPalette.App
                // A page about a title takes its cover's colours, and one about no title in particular the first
                // usable cover's; without a usable colour, and until covers load, pages take the app theme's.
                val storySeed = story.pages.firstNotNullOfOrNull { page -> page.featured?.let { seeds[it.entryId] } }
                RecapStoryPlayer(
                    story = story,
                    paletteOf = { page ->
                        val featured = page.featured
                        val seed = if (featured != null) seeds[featured.entryId] else storySeed
                        seed?.let { palettes.getOrPut(it) { StoryPalette.fromSeed(it) } } ?: themePalette
                    },
                    title = title,
                    footer = footer,
                    includeNsfw = current.includeNsfw,
                    hiddenTitles = current.hiddenTitles,
                    onIncludeNsfwChange = viewModel::setIncludeNsfw,
                    onHide = viewModel::hide,
                    onShowAgain = viewModel::showAgain,
                    onShare = if (imageSharing.isAvailable) {
                        { image ->
                            try {
                                imageSharing.share(context, image, IMAGE_FILE_NAME)
                            } catch (error: Exception) {
                                logcat(LogPriority.ERROR, error)
                                messages.show(MR.strings.statistics_recap_share_failed)
                            }
                        }
                    } else {
                        null
                    },
                    onClose = navigator::pop,
                )
            }
        }
    }

    // A recap that can't be shown keeps the recap's bar, so its screen can be left
    @Composable
    private fun RecapMessage(content: @Composable (Modifier) -> Unit) {
        val navigator = LocalNavigator.currentOrThrow
        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(
                    title = stringResource(MR.strings.statistics_recap),
                    navigateUp = navigator::pop,
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { paddingValues ->
            content(Modifier.padding(paddingValues))
        }
    }
}

private const val IMAGE_FILE_NAME = "statistics_recap.png"

/** How [period] reads above its story and on its pages. */
@Composable
internal fun recapPeriodTitle(period: StatisticsRecapPeriod): String {
    val formats = rememberRecapFormats()
    return when (period) {
        is StatisticsRecapPeriod.Year -> if (period.isSoFar) {
            stringResource(MR.strings.statistics_recap_year_so_far, period.year.toString())
        } else {
            period.year.toString()
        }
        is StatisticsRecapPeriod.Month -> formats.monthYear(period.month)
        is StatisticsRecapPeriod.Window -> period.label
    }
}

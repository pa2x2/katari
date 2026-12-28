package eu.kanade.tachiyomi.ui.entry.open

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.katari.entry.ui.cover.toGridCoverType
import app.katari.entry.ui.length.entryByline
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.feedback.LoadingScreen
import app.katari.presentation.kit.feedback.LoadingSubject
import app.katari.presentation.kit.layout.ScreenFrame
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.FullWindowContent
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.ui.di.LocalAppUiGraph
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import eu.kanade.core.util.ifSourcesLoaded
import eu.kanade.presentation.entry.components.EntryArtworkBackdrop
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.ui.entry.EntryScreen
import tachiyomi.domain.entry.model.Entry
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.roundToInt

/**
 * The wait between a tap on a title that is always one chapter and its reader or player, while its source says what
 * the chapter is. It gives way to the content, or to the details page when that can't open, which says why.
 */
class SingleTitleOpeningScreen(
    private val entryId: Long,
    private val fromSource: Boolean = false,
) : Screen() {

    @Composable
    override fun Content() {
        if (!ifSourcesLoaded()) {
            LoadingScreen()
            return
        }
        val navigator = LocalNavigator.currentOrThrow
        val opener = rememberEntryOpener()
        val viewModel = assistedMetroViewModel<SingleTitleOpeningViewModel, SingleTitleOpeningViewModel.Factory> {
            create(entryId)
        }
        val entry by viewModel.entry.collectAsStateWithLifecycle()
        val target by viewModel.target.collectAsStateWithLifecycle()
        LaunchedEffect(target) {
            target?.let { opener.show(it.entry, it.opens, fromSource, replacesScreen = true) }
        }

        FullWindowContent(Modifier.fillMaxSize()) {
            Scaffold(
                frame = ScreenFrame.Window,
                topBar = { AppBar(titleContent = {}, navigateUp = navigator::pop, containerAlpha = { 0f }) },
            ) { contentPadding ->
                var screen by remember { mutableStateOf<LayoutCoordinates?>(null) }
                var coverBottom by remember { mutableIntStateOf(0) }
                Box(Modifier.onPlaced { screen = it }) {
                    entry?.let {
                        EntryArtworkBackdrop(
                            entry = it,
                            barHeight = contentPadding.calculateTopPadding(),
                            modifier = Modifier.matchParentSize(),
                            end = { coverBottom },
                        )
                    }
                    LoadingScreen(
                        modifier = Modifier.padding(contentPadding),
                        subject = entry?.let {
                            {
                                OpeningTitle(
                                    entry = it,
                                    coverModifier = Modifier.onPlaced { cover ->
                                        val foot = Offset(0f, cover.size.height.toFloat())
                                        coverBottom = screen?.localPositionOf(cover, foot)?.y?.roundToInt() ?: 0
                                    },
                                )
                            }
                        },
                        action = {
                            Button(
                                label = stringResource(MR.strings.action_details),
                                onClick = { navigator.replace(EntryScreen(entryId, fromSource)) },
                                style = ButtonStyle.Text,
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun OpeningTitle(entry: Entry, coverModifier: Modifier) {
    val catalogueFeature = LocalAppUiGraph.current.entryCatalogueFeature
    val coverType = remember(entry.source) {
        catalogueFeature.description(entry.source).itemOrientation.toGridCoverType()
    }
    LoadingSubject(
        title = entry.displayTitle,
        caption = entryByline(entry),
        picture = { modifier ->
            coverType(
                data = entry,
                title = entry.displayTitle,
                modifier = modifier.then(coverModifier),
                raised = true,
            )
        },
    )
}

package eu.kanade.tachiyomi.ui.entry.open

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.katari.presentation.core.entry.entryByline
import app.katari.presentation.core.entry.toGridCoverType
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
                Box {
                    entry?.let { EntryArtworkBackdrop(it, Modifier.matchParentSize()) }
                    LoadingScreen(
                        modifier = Modifier.padding(contentPadding),
                        subject = entry?.let { { OpeningTitle(it) } },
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
private fun OpeningTitle(entry: Entry) {
    val catalogueFeature = LocalAppUiGraph.current.entryCatalogueFeature
    val coverType = remember(entry.source) {
        catalogueFeature.description(entry.source).itemOrientation.toGridCoverType()
    }
    LoadingSubject(
        title = entry.displayTitle,
        caption = entryByline(entry),
        picture = { modifier -> coverType(data = entry, modifier = modifier, raised = true) },
    )
}

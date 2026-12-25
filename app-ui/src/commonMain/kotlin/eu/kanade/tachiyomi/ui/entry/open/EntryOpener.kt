package eu.kanade.tachiyomi.ui.entry.open

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import app.katari.core.platform.PlatformContext
import app.katari.core.platform.currentPlatformContext
import app.katari.entry.interactions.navigation.EntryOpenFeature
import app.katari.entry.interactions.navigation.EntryOpenResult
import app.katari.ui.di.LocalAppUiGraph
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.tachiyomi.ui.entry.EntryScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import tachiyomi.domain.entry.interactor.GetEntry
import tachiyomi.domain.entry.model.Entry

/**
 * Opens a title tapped in a list: its details page, or the content of one that is always one chapter
 * ([GetEntryTapTarget]). Every list a title is picked from opens it here; what asks for the details page itself pushes
 * [EntryScreen].
 */
@Stable
class EntryOpener internal constructor(
    private val navigator: Navigator,
    private val scope: CoroutineScope,
    private val context: PlatformContext,
    private val getEntry: GetEntry,
    private val getTapTarget: GetEntryTapTarget,
    private val openFeature: EntryOpenFeature,
) {
    /**
     * [fromSource] when the title is picked from what its source offers rather than from what the person keeps.
     * [replacesScreen] when the screen asking only led to the title, such as a followed link's, so closing the title
     * skips it.
     */
    fun open(entry: Entry, fromSource: Boolean = false, replacesScreen: Boolean = false) {
        if (entry.singleChapter) {
            scope.launch { show(entry, getTapTarget.await(entry.id), fromSource, replacesScreen) }
        } else {
            show(entry, EntryTapTarget.Details, fromSource, replacesScreen)
        }
    }

    fun open(entryId: Long, fromSource: Boolean = false) {
        scope.launch {
            val entry = getEntry.await(entryId)
            if (entry == null) {
                navigator.push(EntryScreen(entryId, fromSource))
            } else {
                open(entry, fromSource)
            }
        }
    }

    internal fun show(entry: Entry, target: EntryTapTarget, fromSource: Boolean, replacesScreen: Boolean) {
        val details = EntryScreen(entry.id, fromSource)
        when (target) {
            EntryTapTarget.Details -> show(details, replacesScreen)
            EntryTapTarget.UnfetchedContent -> show(SingleTitleOpeningScreen(entry.id, fromSource), replacesScreen)
            is EntryTapTarget.Content -> {
                // The viewer opens over the screen left showing, so closing it leads back there
                if (replacesScreen) navigator.pop()
                if (openFeature.open(context, entry, target.chapter) != EntryOpenResult.Opened) navigator.push(details)
            }
        }
    }

    private fun show(screen: Screen, replacesScreen: Boolean) {
        if (replacesScreen) navigator.replace(screen) else navigator.push(screen)
    }
}

@Composable
fun rememberEntryOpener(): EntryOpener {
    val navigator = LocalNavigator.currentOrThrow
    val scope = rememberCoroutineScope()
    val context = currentPlatformContext()
    val graph = LocalAppUiGraph.current
    return remember(navigator, scope, context, graph) {
        EntryOpener(navigator, scope, context, graph.getEntry, graph.getEntryTapTarget, graph.entryOpenFeature)
    }
}

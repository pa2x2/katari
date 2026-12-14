package eu.kanade.presentation.more.settings.screen.download

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import app.katari.entry.interactions.newchapters.EntryNewChapterAction
import app.katari.ui.di.LocalAppUiGraph
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.tachiyomi.ui.home.HomeScreen
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.library.model.EntryRuleMode
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * How many library series chose [action] for themselves instead of following the setting above, opening the library
 * filtered to the series with their own choice; hidden while there are none.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Composable
internal fun ownNewChapterChoicesRow(action: EntryNewChapterAction): Preference.PreferenceItem.TextPreference {
    val graph = LocalAppUiGraph.current
    val choices by remember(graph) {
        graph.activeProfileProvider.activeProfileIdFlow
            .flatMapLatest(graph.entryNewChapterModesRepository::subscribeLibraryByProfile)
    }.collectAsState(initial = emptyMap())
    val modes = choices.values.mapNotNull { it[action.id] }
    val always = modes.count { it == EntryRuleMode.ALWAYS }
    val never = modes.count { it == EntryRuleMode.NEVER }
    val navigator = LocalNavigator.currentOrThrow
    val scope = rememberCoroutineScope()
    return Preference.PreferenceItem.TextPreference(
        title = stringResource(MR.strings.pref_own_new_chapter_choices),
        subtitle = listOfNotNull(
            always.takeIf { it > 0 }?.let { pluralStringResource(MR.plurals.own_choice_always, it, it) },
            never.takeIf { it > 0 }?.let { pluralStringResource(MR.plurals.own_choice_never, it, it) },
        ).joinToString(" · "),
        visible = modes.isNotEmpty(),
        opensPage = true,
        onClick = {
            graph.libraryPreferences.filterOwnNewChapterChoice.set(TriState.ENABLED_IS)
            scope.launch {
                generateSequence(navigator) { it.parent }.last().popUntilRoot()
                HomeScreen.openTab(HomeScreen.Tab.Library)
            }
        },
    )
}

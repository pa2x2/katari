package eu.kanade.presentation.more.settings.screen.browse.singletitles

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.katari.core.common.SingleTitleOpening
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Add
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.list.ChoiceRow
import app.katari.presentation.kit.list.RowGroupGap
import app.katari.presentation.kit.list.RowGroupHeader
import app.katari.presentation.kit.list.RowGroupItem
import app.katari.presentation.kit.list.RowGroupNote
import app.katari.presentation.kit.list.RowGroupPosition
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.list.rowGroupItems
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.ui.di.LocalAppUiGraph
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.browse.components.BaseSourceItem
import eu.kanade.presentation.browse.components.SourcePickerSheet
import eu.kanade.presentation.util.Screen
import tachiyomi.domain.source.model.Source
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import androidx.compose.runtime.collectAsState as collectFlowAsState

/** What tapping a title that is always one chapter opens: the profile's choice, and the sources that differ from it. */
class SingleTitlesScreen : Screen() {

    @Composable
    override fun Content() {
        val graph = LocalAppUiGraph.current
        val navigator = LocalNavigator.currentOrThrow
        val customPreferences = remember { graph.customPreferences }
        val sourceManager = remember { graph.sourceManager }
        val default by customPreferences.singleTitleOpening.collectAsState()
        val overrides by customPreferences.singleTitleOpeningOverrides.collectAsState()
        val allSources by remember { graph.sourceRepository.getSources() }.collectFlowAsState(initial = emptyList())
        val sources = remember(allSources) {
            allSources
                .filter { it.catalogue != null }
                .distinctBy(Source::id)
                .sortedBy { it.visualName.lowercase() }
        }
        val overriddenSources = overrides.keys
            .map { id -> sources.find { it.id == id } ?: sourceManager.getDisplayInfo(id).toSource() }
            .sortedBy { it.visualName.lowercase() }
        var showSourcePicker by rememberSaveable { mutableStateOf(false) }
        var editedSourceId by rememberSaveable { mutableStateOf<Long?>(null) }

        Scaffold(
            topBar = { AppBar(title = stringResource(MR.strings.single_titles), navigateUp = navigator::pop) },
        ) { contentPadding ->
            RowList(modifier = Modifier.fillMaxSize(), contentPadding = contentPadding) {
                item { RowGroupHeader(stringResource(MR.strings.pref_browse_long_press_action_default_profile)) }
                item { RowGroupNote(stringResource(MR.strings.single_titles_summary)) }
                rowGroupItems(SingleTitleOpening.entries, key = { it.name }) { opening ->
                    ChoiceRow(
                        title = stringResource(opening.labelRes),
                        selected = opening == default,
                        onClick = { customPreferences.singleTitleOpening.set(opening) },
                    )
                }
                item { RowGroupGap() }
                item { RowGroupHeader(stringResource(MR.strings.pref_browse_long_press_action_source_overrides)) }
                if (overriddenSources.isEmpty()) {
                    item {
                        RowGroupNote(stringResource(MR.strings.pref_browse_long_press_action_no_source_overrides))
                    }
                }
                // The overriding sources and the row that adds one share a card
                val rows = overriddenSources.size + 1
                items(overriddenSources.size, key = { "source:${overriddenSources[it].id}" }) { index ->
                    val source = overriddenSources[index]
                    RowGroupItem(RowGroupPosition.of(index, rows)) {
                        BaseSourceItem(
                            source = source,
                            detail = stringResource(overrides.getValue(source.id).labelRes),
                            onClickItem = { editedSourceId = source.id },
                        )
                    }
                }
                item {
                    RowGroupItem(RowGroupPosition.of(rows - 1, rows)) {
                        SettingsRow(
                            title = stringResource(MR.strings.pref_browse_long_press_action_add_source_override),
                            icon = MaterialSymbols.Rounded.Add,
                            onClick = { showSourcePicker = true },
                        )
                    }
                }
            }
        }

        if (showSourcePicker) {
            SourcePickerSheet(
                title = stringResource(MR.strings.select_source),
                sources = sources.filterNot { it.id in overrides },
                onSelect = {
                    showSourcePicker = false
                    editedSourceId = it.id
                },
                onDismissRequest = { showSourcePicker = false },
            )
        }
        editedSourceId?.let { sourceId ->
            SourceSingleTitlesDialog(
                sourceId = sourceId,
                sourceName = sourceManager.getDisplayInfo(sourceId).name,
                onDismissRequest = { editedSourceId = null },
            )
        }
    }
}

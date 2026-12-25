package app.katari.tools.uikitgallery.window

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.katari.presentation.kit.control.SegmentedButtons
import app.katari.presentation.kit.feedback.NoResults
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.list.ChoiceRow
import app.katari.presentation.kit.list.ControlRow
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.RowGroupHeader
import app.katari.presentation.kit.list.RowGroupItem
import app.katari.presentation.kit.list.RowGroupPosition
import app.katari.presentation.kit.list.SelectRow
import app.katari.presentation.kit.list.ToggleRow
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.navigation.SearchAppBar
import app.katari.tools.uikitgallery.stage.StageFontScale
import app.katari.tools.uikitgallery.stage.StageSettings
import app.katari.tools.uikitgallery.stage.StageSize
import app.katari.tools.uikitgallery.stories.StoryGroups
import app.katari.tools.uikitgallery.story.Story
import eu.kanade.domain.ui.model.AppTheme
import tachiyomi.presentation.core.i18n.stringResource

/** The list of stories, found by their title or by a component they show, under what the stage shows them in. */
@Composable
fun GalleryControls(
    story: Story,
    onStoryPick: (Story) -> Unit,
    settings: StageSettings,
    onSettingsChange: (StageSettings) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf<String?>(null) }
    val groups = StoryGroups.mapNotNull { group ->
        val found = group.stories.filter { it.answers(query.orEmpty()) }
        if (found.isEmpty()) null else group.title to found
    }
    Scaffold(
        topBar = {
            SearchAppBar(
                title = "UI kit",
                searchQuery = query,
                onChangeSearchQuery = { query = it },
                placeholderText = "Story or component",
            )
        },
    ) { padding ->
        RowList(contentPadding = padding) {
            if (query.isNullOrEmpty()) item { StageControls(settings, onSettingsChange) }
            if (groups.isEmpty()) item { NoResults() }
            groups.forEach { (title, stories) ->
                item(key = title) { RowGroupHeader(title) }
                stories.forEachIndexed { index, each ->
                    item(key = each.id) {
                        RowGroupItem(RowGroupPosition.of(index, stories.size)) {
                            ChoiceRow(each.title, selected = each.id == story.id, onClick = { onStoryPick(each) })
                        }
                    }
                }
            }
        }
    }
}

private fun Story.answers(query: String): Boolean =
    title.contains(query, ignoreCase = true) || shows.any { it.contains(query, ignoreCase = true) }

@Composable
private fun StageControls(settings: StageSettings, onChange: (StageSettings) -> Unit) {
    // Themes that are no longer offered have no name
    val themes = AppTheme.entries.filter { it.titleRes != null }
    Column {
        RowGroupHeader("Shown in")
        RowGroup {
            row {
                SelectRow(
                    label = "Theme",
                    options = themes.map { theme -> theme.titleRes?.let { stringResource(it) }.orEmpty() },
                    selectedIndex = themes.indexOf(settings.theme),
                    onSelect = { onChange(settings.copy(theme = themes[it])) },
                )
            }
            row {
                SelectRow(
                    label = "Window",
                    options = StageSize.entries.map { "${it.title}, ${it.width} × ${it.height}" },
                    selectedIndex = settings.size.ordinal,
                    onSelect = { onChange(settings.sized(StageSize.entries[it])) },
                )
            }
            row {
                ControlRow(title = "Font size") {
                    SegmentedButtons(
                        options = StageFontScale.entries,
                        selected = settings.fontScale,
                        onSelect = { onChange(settings.copy(fontScale = it)) },
                        label = { it.title },
                    )
                }
            }
            row { ToggleRow("Worked with a mouse", settings.mouse, { onChange(settings.copy(mouse = it)) }) }
            row { ToggleRow("Dark", settings.dark, { onChange(settings.copy(dark = it)) }) }
            row {
                ToggleRow("Pure black", settings.amoled, {
                    onChange(settings.copy(amoled = it))
                }, enabled = settings.dark)
            }
            row { ToggleRow("Right to left", settings.rightToLeft, { onChange(settings.copy(rightToLeft = it)) }) }
            row { ToggleRow("Reduced motion", settings.reducedMotion, { onChange(settings.copy(reducedMotion = it)) }) }
        }
    }
}

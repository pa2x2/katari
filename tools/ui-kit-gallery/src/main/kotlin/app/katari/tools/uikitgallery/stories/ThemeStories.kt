package app.katari.tools.uikitgallery.stories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.roundedfilled.PlayArrow
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.button.FloatingActionButton
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.content.CoverLettering
import app.katari.presentation.kit.list.RowGroupItem
import app.katari.presentation.kit.list.RowGroupPosition
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.shortcut.KeyboardShortcutRegistry
import app.katari.presentation.kit.surface.ScreentoneBackdrop
import app.katari.presentation.kit.surface.StatusPill
import app.katari.presentation.kit.surface.StatusTone
import app.katari.presentation.kit.surface.Surface
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.tools.uikitgallery.stage.LocalStageSettings
import app.katari.tools.uikitgallery.stage.StageTheme
import app.katari.tools.uikitgallery.story.SideBySide
import app.katari.tools.uikitgallery.story.Specimen
import app.katari.tools.uikitgallery.story.specimens
import eu.kanade.domain.ui.model.AppTheme

internal val ThemeStories = listOf(
    specimens("colour-themes", "Every colour theme") {
        val settings = LocalStageSettings.current
        AppTheme.entries.filter { it.titleRes != null }.forEach { theme ->
            StageTheme(settings.copy(theme = theme), remember { KeyboardShortcutRegistry() }) {
                Surface(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(top = KatariTheme.spacing.s)) { Specimen(theme.name) { ThemeSample() } }
                }
            }
        }
    },
)

/** The kit's colour pairs a theme most often gets wrong: words on each of its fills. */
@Composable
private fun ThemeSample() {
    Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s)) {
        Box(Modifier.fillMaxWidth()) {
            ScreentoneBackdrop(rememberSampleTone(), Modifier.matchParentSize(), end = { it })
            IconButton(MaterialSymbols.RoundedFilled.PlayArrow, "Start", onClick = {})
        }
        SideBySide { StatusTone.entries.forEach { StatusPill(it.name, it) } }
        SideBySide {
            Button("Filled", {})
            Button("Tonal", {}, style = ButtonStyle.Tonal)
            Button("Text", {}, style = ButtonStyle.Text)
            Button("Delete", {}, destructive = true)
        }
        SideBySide {
            FloatingActionButton("Start", MaterialSymbols.RoundedFilled.PlayArrow, {})
            FloatingActionButton("Resume · Ch. 6", MaterialSymbols.RoundedFilled.PlayArrow, {}, progress = 0.5f)
        }
        SideBySide {
            val width = Modifier.width(KatariTheme.sizes.artworkLarge * 1.5f)
            TitleCover("Twenty Years After", width, CoverLettering.Title())
            TitleCover("Twenty Years After", width, CoverLettering.Initial)
        }
        Column {
            RowGroupItem(RowGroupPosition.First) { SettingsRow("Row in a card", subtitle = "Its second line") }
            RowGroupItem(RowGroupPosition.Last, selected = true) {
                SettingsRow("Selected row", subtitle = "Its second line")
            }
        }
    }
}

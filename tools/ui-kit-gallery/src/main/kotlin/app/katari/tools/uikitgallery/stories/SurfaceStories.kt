package app.katari.tools.uikitgallery.stories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.menu.MenuPill
import app.katari.presentation.kit.surface.Card
import app.katari.presentation.kit.surface.CardStyle
import app.katari.presentation.kit.surface.GroupCard
import app.katari.presentation.kit.surface.InfoTile
import app.katari.presentation.kit.surface.InfoTileAction
import app.katari.presentation.kit.surface.InfoTileRow
import app.katari.presentation.kit.surface.NoticeCard
import app.katari.presentation.kit.surface.NoticeTone
import app.katari.presentation.kit.surface.PaneDivider
import app.katari.presentation.kit.surface.Pill
import app.katari.presentation.kit.surface.SelectableCard
import app.katari.presentation.kit.surface.StatusPill
import app.katari.presentation.kit.surface.StatusTone
import app.katari.presentation.kit.surface.StoryBanner
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.tools.uikitgallery.story.SideBySide
import app.katari.tools.uikitgallery.story.Specimen
import app.katari.tools.uikitgallery.story.specimens

internal val SurfaceStories = listOf(
    specimens("cards", "Cards", "Card", "GroupCard", "SelectableCard", "InfoTileRow", "InfoTile", "PaneDivider") {
        CardStyle.entries.forEach { style ->
            Specimen("Card, $style: plain, highlighted, off") {
                Row(horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s)) {
                    Card(Modifier.weight(1f), style, onClick = {}) { CardText() }
                    Card(Modifier.weight(1f), style, onClick = {}, highlighted = true) { CardText() }
                    Card(Modifier.weight(1f), style, onClick = {}, enabled = false) { CardText() }
                }
            }
        }
        Specimen("GroupCard, plain and raised") {
            Row(horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s)) {
                GroupCard(Modifier.weight(1f)) { CardText() }
                GroupCard(Modifier.weight(1f), raised = true) { CardText() }
            }
        }
        Specimen("SelectableCard: unselected, selected, off") {
            Row(horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s)) {
                SelectableCard(false, {}, Modifier.weight(1f)) {
                    CardLines()
                }
                SelectableCard(true, {}, Modifier.weight(1f)) {
                    CardLines()
                }
                SelectableCard(false, {}, Modifier.weight(1f), enabled = false) {
                    CardLines()
                }
            }
        }
        Specimen("InfoTileRow") {
            InfoTileRow {
                InfoTile("1.4.32", "Version")
                InfoTile("English", "Language", onClick = {})
                InfoTile("18+", "Age rating", valueTone = ContentTone.Error, onClick = {}, action = InfoTileAction.Edit)
            }
        }
        Specimen("PaneDivider") { PaneDivider() }
    },
    specimens("notices", "Notices and pills", "NoticeCard", "Pill", "StatusPill", "MenuPill", "StoryBanner") {
        Specimen("NoticeCard: tones, action, both actions, progress") {
            Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s)) {
                NoticeCard("This source is paused until tomorrow.", NoticeTone.Info)
                NoticeCard("No store updates this extension.", NoticeTone.Warning, onClick = {})
                NoticeCard("Backups are off.", NoticeTone.Warning, actionLabel = "Turn on")
                NoticeCard(
                    "A new version of the video add-on fixes subtitles in some files.",
                    NoticeTone.Info,
                    actionLabel = "Update",
                    dismissLabel = "Not now",
                )
                NoticeCard("Restoring your library", NoticeTone.Info, progress = { 0.4f })
            }
        }
        Specimen("Pill, StatusPill, MenuPill") {
            SideBySide {
                Pill("40%")
                Pill("Unread, downloaded", onClick = {})
                StatusTone.entries.forEach { StatusPill(it.name, it) }
                MenuPill({}) { Text("Trending", role = TextRole.Label) }
            }
        }
        Specimen("StoryBanner") {
            StoryBanner({}) { Text("Your December recap is here", role = TextRole.SectionTitle) }
        }
    },
)

@Composable
private fun CardText() {
    Column(Modifier.padding(KatariTheme.spacing.m)) { CardLines() }
}

@Composable
private fun CardLines() {
    Text("DeepL", role = TextRole.SectionTitle)
    Text("Needs a key", role = TextRole.Supporting)
}

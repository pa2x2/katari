package app.katari.tools.uikitgallery.stories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.KeyboardArrowDown
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.content.SchematicPart
import app.katari.presentation.kit.content.StoryLetterRole
import app.katari.presentation.kit.content.StoryLetters
import app.katari.presentation.kit.content.StoryWords
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.content.schematic
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.SettingsRow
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
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.surface.background
import app.katari.presentation.kit.surface.backgroundHalo
import app.katari.presentation.kit.surface.fadeIntoBackground
import app.katari.presentation.kit.surface.groupCardBehind
import app.katari.presentation.kit.surface.pulsingHighlight
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.StoryPalette
import app.katari.presentation.kit.theme.StoryTheme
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
        Specimen("NoticeCard: tones, action, both actions, progress, detail") {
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
                NoticeCard(
                    "Waiting for a network",
                    NoticeTone.Info,
                    actionLabel = "Choose folder",
                    detail = "Downloads go on once it is back.",
                )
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
    specimens(
        "drawn-backgrounds",
        "Backgrounds and marks a modifier draws",
        "Modifier.pulsingHighlight",
        "Modifier.groupCardBehind",
        "Modifier.backgroundHalo",
        "Modifier.fadeIntoBackground",
        "Modifier.schematic",
    ) {
        Specimen("pulsingHighlight, on the row a search opened", bleeds = true) {
            RowGroup {
                row { SettingsRow("Page gap", modifier = Modifier.pulsingHighlight(Unit), onClick = {}) }
                row { SettingsRow("Crop borders", onClick = {}) }
            }
        }
        Specimen("groupCardBehind, round what is pinned") {
            Row(
                Modifier.fillMaxWidth().groupCardBehind { Rect(Offset.Zero, size) }.padding(KatariTheme.spacing.m),
                Arrangement.spacedBy(KatariTheme.spacing.s),
            ) { repeat(3) { SampleCover(it, Modifier.width(KatariTheme.sizes.artworkLarge)) } }
        }
        Specimen("fadeIntoBackground over long text, with backgroundHalo behind the button on it") {
            Box(contentAlignment = Alignment.BottomCenter) {
                Text(LONG_TEXT, role = TextRole.Body)
                Box(Modifier.matchParentSize().fadeIntoBackground())
                Box(Modifier.backgroundHalo()) { IconButton(MaterialSymbols.Rounded.KeyboardArrowDown, "Show all", {}) }
            }
        }
        Specimen("schematic: every part, on the part it lies on") {
            Column(
                Modifier.schematic(SchematicPart.Backdrop).padding(KatariTheme.spacing.s),
                Arrangement.spacedBy(KatariTheme.spacing.s),
            ) {
                SchematicLine(SchematicPart.Accent)
                Row(horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s)) {
                    repeat(3) { SampleSchematicItem() }
                }
                SchematicLine(SchematicPart.Line)
                Box(Modifier.schematic(SchematicPart.Panel).padding(KatariTheme.spacing.s)) { SampleSchematicItem() }
            }
        }
    },
    specimens(
        "story-theme",
        "StoryTheme, a recap's own colours and letters",
        "StoryTheme",
        "StoryLetters",
        "StoryWords",
    ) {
        listOf(STORY_RED to true, STORY_GREEN to false, STORY_BLUE to true).forEach { (seed, deep) ->
            StoryPage("From the colour ${seed.toUInt().toString(16)}, ${if (deep) "deep" else "pale"}", seed, deep) {
                Text("128 chapters", role = TextRole.ScreenTitle)
                Text("Read in December", role = TextRole.Supporting, tone = ContentTone.Secondary)
                Button("Next", {})
            }
        }
        StoryPage("StoryLetters, each role", STORY_BLUE, deep = true) {
            StoryLetterRole.entries.filterNot { it in STORY_BOX_ROLES }.forEach { StoryLetters("In 2026", it) }
        }
        StoryPage("StoryLetters fitting: a long figure, long names, Japanese", STORY_GREEN, deep = false) {
            StoryLetters("1,204,512", StoryLetterRole.Hero)
            StoryLetters(STORY_LONG_NAME, StoryLetterRole.Title)
            StoryLetters("ジーキル博士とハイド氏の怪事件 2", StoryLetterRole.Title)
            listOf("Sintel", STORY_LONG_NAME).forEach { name ->
                StoryLetters(
                    name,
                    StoryLetterRole.Boxed,
                    Modifier.height(KatariTheme.sizes.artworkLarge).fillMaxWidth(),
                )
            }
        }
        StoryPage("StoryWords: usual shares, long names", STORY_RED, deep = false) {
            Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xl)) {
                StoryWords(listOf("Mystery", "Romance", "Gothic"), listOf(0.71f, 0.51f, 0.33f))
                StoryWords(listOf("Psychological", "Female Protagonist"), listOf(0.96f, 0.88f))
            }
        }
    },
)

@Composable
private fun SampleSchematicItem() {
    Column(
        Modifier.schematic(SchematicPart.Block).padding(KatariTheme.spacing.xs),
        Arrangement.spacedBy(KatariTheme.spacing.xs),
    ) {
        Box(Modifier.size(KatariTheme.sizes.artworkLarge).schematic(SchematicPart.BlockArt))
        SchematicLine(SchematicPart.BlockLine)
    }
}

@Composable
private fun SchematicLine(part: SchematicPart) {
    Box(Modifier.size(KatariTheme.sizes.artworkLarge, KatariTheme.spacing.xs).schematic(part))
}

@Composable
private fun StoryPage(title: String, seed: Int, deep: Boolean, content: @Composable () -> Unit) {
    Specimen(title) {
        StoryTheme(StoryPalette.fromSeed(seed, deep), page = true) {
            Column(Modifier.fillMaxWidth().background(SurfaceContainer.Background).padding(KatariTheme.spacing.l)) {
                content()
            }
        }
    }
}

private val STORY_BOX_ROLES = setOf(StoryLetterRole.Backdrop, StoryLetterRole.Boxed)
private const val STORY_LONG_NAME =
    "The Life and Strange Surprizing Adventures of Robinson Crusoe, of York, Mariner"
private const val LONG_TEXT =
    "An elf who outlived her party sets out again on the road they once took, to learn what the ten years with them " +
        "meant to her, and picks up an apprentice who walks faster than she remembers people doing."
private const val STORY_RED = 0xFFB3261E.toInt()
private const val STORY_GREEN = 0xFF386A20.toInt()
private const val STORY_BLUE = 0xFF0061A4.toInt()

@Composable
private fun CardText() {
    Column(Modifier.padding(KatariTheme.spacing.m)) { CardLines() }
}

@Composable
private fun CardLines() {
    Text("DeepL", role = TextRole.SectionTitle)
    Text("Needs a key", role = TextRole.Supporting)
}

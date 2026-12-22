package app.katari.tools.uikitgallery.stories

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Block
import app.katari.icons.materialsymbols.rounded.Devices
import app.katari.icons.materialsymbols.rounded.Download
import app.katari.icons.materialsymbols.rounded.Folder
import app.katari.icons.materialsymbols.rounded.LiveTv
import app.katari.icons.materialsymbols.rounded.Mobile
import app.katari.icons.materialsymbols.rounded.Search
import app.katari.icons.materialsymbols.rounded.Share
import app.katari.icons.materialsymbols.rounded.TextFields
import app.katari.icons.materialsymbols.rounded.Translate
import app.katari.icons.materialsymbols.rounded.Warning
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.dialog.ChoiceDialog
import app.katari.presentation.kit.dialog.ConfirmDialog
import app.katari.presentation.kit.dialog.Dialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.dialog.ProgressDialog
import app.katari.presentation.kit.field.DatePickerDialog
import app.katari.presentation.kit.field.TimePickerDialog
import app.katari.presentation.kit.field.rememberDatePickerState
import app.katari.presentation.kit.field.rememberTimePickerState
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.list.CheckRow
import app.katari.presentation.kit.list.ChoiceRow
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.RowGroupHeader
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.list.SliderRow
import app.katari.presentation.kit.list.SortRow
import app.katari.presentation.kit.list.ToggleRow
import app.katari.presentation.kit.list.TriStateRow
import app.katari.presentation.kit.menu.CheckMenuItem
import app.katari.presentation.kit.menu.DropdownMenu
import app.katari.presentation.kit.menu.DropdownMenuDivider
import app.katari.presentation.kit.menu.DropdownMenuItem
import app.katari.presentation.kit.menu.NestedMenuItem
import app.katari.presentation.kit.menu.OverflowMenu
import app.katari.presentation.kit.menu.RadioMenuItem
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.sheet.DetailsLink
import app.katari.presentation.kit.sheet.DetailsSection
import app.katari.presentation.kit.sheet.DetailsSheet
import app.katari.presentation.kit.sheet.PickerChoice
import app.katari.presentation.kit.sheet.PickerPopover
import app.katari.presentation.kit.sheet.Sheet
import app.katari.presentation.kit.sheet.SheetActions
import app.katari.presentation.kit.sheet.SheetHeader
import app.katari.presentation.kit.sheet.SheetSplitList
import app.katari.presentation.kit.sheet.TabbedSheet
import app.katari.presentation.kit.sheet.popoverAnchor
import app.katari.presentation.kit.sheet.rememberPopoverAnchor
import app.katari.presentation.kit.surface.ArtworkTile
import app.katari.presentation.kit.surface.ArtworkTileSize
import app.katari.presentation.kit.surface.StatusPill
import app.katari.presentation.kit.surface.StatusTone
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.tools.uikitgallery.story.window
import tachiyomi.core.common.preference.TriState

private enum class SampleTab { Filter, Sort, Display }

internal val OverlayStories = listOf(
    window("sheet", "Sheet", "Sheet", "SheetHeader", "SheetActions", "RowList") {
        BehindOverlay()
        Sheet({}) {
            Column {
                SheetHeader("Merge titles", subtitle = "2 titles become one", actions = {
                    IconButton(MaterialSymbols.Rounded.Search, "Search", {})
                })
                RowList(Modifier.weight(1f, fill = false)) {
                    item { RowGroupHeader("Keep") }
                    item {
                        RowGroup {
                            row { CheckRow("Reading progress", true, {}) }
                            row { CheckRow("Categories", true, {}, subtitle = "Reading, Favourites") }
                            row { ToggleRow("Remove the other title", false, {}) }
                            row { ChoiceRow("Cover of the first", true, {}) }
                            row { ChoiceRow("Cover of the second", false, {}) }
                        }
                    }
                }
                SheetActions(DialogAction("Merge", {}), dismiss = DialogAction("Cancel", {}))
            }
        }
    },
    window("tabbed-sheet", "TabbedSheet", "TabbedSheet") {
        BehindOverlay()
        TabbedSheet({}, SampleTab.entries, { it.name }) { tab ->
            RowGroupHeader(tab.name)
            RowGroup {
                TriState.entries.forEach { state -> row { TriStateRow("Downloaded", state, {}) } }
                row { SortRow("Alphabetical", false, {}) }
                row { SliderRow("Cover size", 3, 1..5, {}) }
            }
        }
    },
    window("details-sheet", "Sheets about one thing", "DetailsSheet", "DetailsSection", "ChapterSheet") {
        BehindOverlay()
        DetailsSheet(
            "DeepL",
            {},
            subtitle = "Translation engine",
            artwork = { ArtworkTile(ArtworkTileSize.Header) { Icon(MaterialSymbols.Rounded.Translate, null) } },
            status = { StatusPill("Ready", StatusTone.Ready) },
            links = listOf(DetailsLink("Website", {}, "deepl.com"), DetailsLink("Privacy policy", {})),
        ) {
            DetailsSection("What it does", "Translates text on a server. Your text leaves the device.")
            DetailsSection("Languages", "31 languages, Japanese and Korean among them.")
        }
    },
    window("split-sheet", "Sheet in two parts", "SheetSplitList") {
        BehindOverlay()
        Sheet({}) {
            Column {
                SheetHeader("Filter extensions")
                SheetSplitList(
                    start = {
                        item { RowGroupHeader("Type") }
                        item {
                            RowGroup { listOf("Manga", "Anime", "Books").forEach { row { CheckRow(it, true, {}) } } }
                        }
                    },
                    end = {
                        item { RowGroupHeader("Languages") }
                        item {
                            RowGroup {
                                listOf("English", "Japanese", "Korean", "Polish", "Spanish").forEach {
                                    row {
                                        CheckRow(
                                            it,
                                            it == "English",
                                            {},
                                        )
                                    }
                                }
                            }
                        }
                    },
                )
            }
        }
    },
    window("popover", "Popover", "Popover", "PickerPopover", "rememberPopoverAnchor") {
        val anchor = rememberPopoverAnchor()
        var open by remember { mutableStateOf(false) }
        // Opened once the button is on screen: with no place to point at, a popover is a sheet
        LaunchedEffect(Unit) {
            repeat(2) { withFrameNanos {} }
            open = true
        }
        Scaffold(topBar = { AppBar("Frieren") }) { padding ->
            Box(Modifier.fillMaxSize().padding(padding).padding(KatariTheme.spacing.l)) {
                Button("Download on", { open = true }, Modifier.popoverAnchor(anchor))
            }
        }
        if (open) {
            PickerPopover(
                anchor,
                "Download on",
                listOf(
                    PickerChoice("a", "This device", MaterialSymbols.Rounded.Devices, {}),
                    PickerChoice("b", "Tablet", MaterialSymbols.Rounded.Mobile, {
                    }, subtitle = "Offline since Monday", enabled = false),
                    PickerChoice("c", "Living room", MaterialSymbols.Rounded.LiveTv, {
                    }, subtitle = "Almost full", subtitleTone = ContentTone.Warning),
                ),
                { open = false },
                subtitle = "3 chapters",
            )
        }
    },
    window("dialog", "Dialog", "Dialog", "DialogActions", "ConfirmDialog") {
        BehindOverlay()
        ConfirmDialog(
            "Remove 3 titles from the library?",
            "Their downloads stay on the device until you delete them.",
            "Remove",
            {
            },
            {},
            destructive = true,
            learnMore = {},
        )
    },
    window("dialog-actions", "Dialog with three actions and an icon", "Dialog") {
        BehindOverlay()
        Dialog(
            {},
            "Keep the changes?",
            DialogAction("Save changes", {}),
            dismiss = DialogAction("Keep editing", {}),
            neutral = DialogAction("Discard", {}, destructive = true),
            icon = MaterialSymbols.Rounded.Warning,
        ) { Text("You changed the cover and two categories.") }
    },
    window("choice-dialog", "ChoiceDialog", "ChoiceDialog", "DialogScrollEdges") {
        BehindOverlay()
        ChoiceDialog(
            "Skip by",
            (1..30).map { "${it * 5} seconds" },
            { it },
            {},
            dismiss = DialogAction("Cancel", {}),
        ) { ChoiceRow(it, it == "10 seconds", {}) }
    },
    window("progress-dialog", "ProgressDialog", "ProgressDialog") {
        BehindOverlay()
        ProgressDialog("Moving downloads, 12 of 80", title = "Changing the folder", progress = {
            0.15f
        }, cancel = DialogAction("Cancel", {}))
    },
    window("date-dialog", "DatePickerDialog", "DatePickerDialog") {
        BehindOverlay()
        DatePickerDialog("Read on", rememberDatePickerState(), "Set", {}, {})
    },
    window("time-dialog", "TimePickerDialog", "TimePickerDialog") {
        BehindOverlay()
        TimePickerDialog("Remind at", rememberTimePickerState(21, 30, is24Hour = false), DialogAction("Set", {}), {})
    },
    window(
        "menu", "Menu",
        "DropdownMenu", "DropdownMenuItem", "CheckMenuItem", "RadioMenuItem", "NestedMenuItem", "DropdownMenuDivider",
        "OverflowMenu", "ContextMenu", "ContextMenuBox",
    ) {
        Scaffold(topBar = { AppBar("Library", actions = { OverflowMenu {} }) }) { padding ->
            Box(Modifier.fillMaxSize().padding(padding).padding(KatariTheme.spacing.l)) {
                DropdownMenu(true, {}) {
                    DropdownMenuItem("Share", {}, icon = MaterialSymbols.Rounded.Share)
                    DropdownMenuItem("Download", {
                    }, icon = MaterialSymbols.Rounded.Download, supportingLabel = "3 chapters")
                    DropdownMenuItem("Not here", {}, icon = MaterialSymbols.Rounded.Block, enabled = false)
                    DropdownMenuItem("No icon", {})
                    DropdownMenuItem("Selected", {}, selected = true)
                    DropdownMenuDivider()
                    CheckMenuItem("Show badges", true, {})
                    CheckMenuItem("Show titles", false, {}, icon = MaterialSymbols.Rounded.TextFields)
                    DropdownMenuDivider()
                    RadioMenuItem("Newest first", true, {})
                    RadioMenuItem("Oldest first", false, {})
                    NestedMenuItem("Move to", icon = MaterialSymbols.Rounded.Folder) {}
                }
            }
        }
    },
)

/** A screen for an overlay to lie over, so its shade and edges show. */
@Composable
internal fun BehindOverlay() {
    Scaffold(topBar = { AppBar("Library", navigateUp = {}) }) { padding ->
        RowList(contentPadding = padding) {
            item {
                RowGroup {
                    repeat(12) { index ->
                        row { SettingsRow("Row ${index + 1}", subtitle = "Behind the overlay", onClick = {}) }
                    }
                }
            }
        }
    }
}

package app.katari.tools.uikitgallery.stories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.PopupPositionProvider
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Block
import app.katari.icons.materialsymbols.rounded.Devices
import app.katari.icons.materialsymbols.rounded.Download
import app.katari.icons.materialsymbols.rounded.Folder
import app.katari.icons.materialsymbols.rounded.LiveTv
import app.katari.icons.materialsymbols.rounded.Mobile
import app.katari.icons.materialsymbols.rounded.Refresh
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
import app.katari.presentation.kit.dialog.FullScreenDialog
import app.katari.presentation.kit.dialog.LockScreen
import app.katari.presentation.kit.dialog.PictureViewer
import app.katari.presentation.kit.dialog.ProgressDialog
import app.katari.presentation.kit.dialog.WebPageDialog
import app.katari.presentation.kit.field.DatePickerDialog
import app.katari.presentation.kit.field.TimePickerDialog
import app.katari.presentation.kit.field.rememberDatePickerState
import app.katari.presentation.kit.field.rememberTimePickerState
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.layout.ScreenFrame
import app.katari.presentation.kit.list.ChapterLock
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
import app.katari.presentation.kit.menu.ContextMenu
import app.katari.presentation.kit.menu.ContextMenuBox
import app.katari.presentation.kit.menu.DropdownMenu
import app.katari.presentation.kit.menu.DropdownMenuDivider
import app.katari.presentation.kit.menu.DropdownMenuItem
import app.katari.presentation.kit.menu.DropdownMenuProblem
import app.katari.presentation.kit.menu.NestedMenuItem
import app.katari.presentation.kit.menu.OverflowMenu
import app.katari.presentation.kit.menu.RadioMenuItem
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.sheet.ChapterSheet
import app.katari.presentation.kit.sheet.DetailsLink
import app.katari.presentation.kit.sheet.DetailsSection
import app.katari.presentation.kit.sheet.DetailsSheet
import app.katari.presentation.kit.sheet.ListWithDetails
import app.katari.presentation.kit.sheet.PickerChoice
import app.katari.presentation.kit.sheet.PickerPopover
import app.katari.presentation.kit.sheet.Sheet
import app.katari.presentation.kit.sheet.SheetActions
import app.katari.presentation.kit.sheet.SheetHeader
import app.katari.presentation.kit.sheet.SheetListDetail
import app.katari.presentation.kit.sheet.SheetSplitList
import app.katari.presentation.kit.sheet.SheetSummaryList
import app.katari.presentation.kit.sheet.TabbedSheet
import app.katari.presentation.kit.sheet.popoverAnchor
import app.katari.presentation.kit.sheet.rememberPopoverAnchor
import app.katari.presentation.kit.shortcut.KeyboardShortcutHandler
import app.katari.presentation.kit.shortcut.KeyboardShortcutRegistry
import app.katari.presentation.kit.shortcut.KeyboardShortcutsHost
import app.katari.presentation.kit.shortcut.ScreenShortcuts
import app.katari.presentation.kit.surface.ArtworkTile
import app.katari.presentation.kit.surface.ArtworkTileSize
import app.katari.presentation.kit.surface.FloatingPanel
import app.katari.presentation.kit.surface.StatusPill
import app.katari.presentation.kit.surface.StatusTone
import app.katari.presentation.kit.surface.Surface
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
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
    window("chapter-sheet", "ChapterSheet", "ChapterSheet") {
        BehindOverlay()
        ChapterSheet(
            "Episode 4 – The Land Where Souls Rest",
            {},
            DialogAction("Play", {}),
            date = "Yesterday",
            duration = "24 min",
            scanlator = "Dawn Subs",
            summary = "Frieren and Fern reach the end of the northern road and stay for the winter.",
            preview = { SampleArt(3, it) },
        )
    },
    window("chapter-sheet-locked", "ChapterSheet of a locked chapter", "ChapterSheet") {
        BehindOverlay()
        ChapterSheet(
            "Capítulo 131",
            {},
            DialogAction("Open in web view", {}),
            language = "Portuguese (Brazil)",
            date = "Today",
            preview = { SampleArt(3, it) },
            previewAspectRatio = 1f,
            lock = ChapterLock("Unlocks in 9 days", scheduled = true),
            note = "3 coins, or free with a pass",
            counts = "12K views · 340 likes",
        )
    },
    window("details-sheet", "Sheets about one thing", "DetailsSheet", "DetailsSection") {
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
        Sheet({}, frame = ScreenFrame.ListDetail) {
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
                    PickerChoice("d", "Laptop", MaterialSymbols.Rounded.Devices, {
                    }, subtitle = "Signed out", firstStep = PickerChoice.FirstStep("Sign in") {}),
                ),
                { open = false },
                subtitle = "3 chapters",
            )
        }
    },
    window("list-and-detail-sheet", "Sheet with a list and what a row holds", "SheetListDetail") {
        BehindOverlay()
        Sheet({}, frame = ScreenFrame.ListDetail) {
            Column {
                SheetHeader("Add a feed")
                SheetListDetail(
                    list = { detailBeside ->
                        item { RowGroupHeader("Sources") }
                        item {
                            RowGroup {
                                row { SettingsRow("MangaDex", opensPage = !detailBeside, onClick = {}) }
                                row { SettingsRow("Comick", onClick = {}) }
                            }
                        }
                    },
                    detail = {
                        item { RowGroupHeader("Feeds of MangaDex") }
                        item { RowGroup { listOf("Popular", "Latest").forEach { row { CheckRow(it, true, {}) } } } }
                    },
                )
            }
        }
    },
    window("summary-sheet", "Sheet with a summary beside its list", "SheetSummaryList") {
        BehindOverlay()
        Sheet({}, frame = ScreenFrame.ListDetail) {
            Column {
                SheetHeader("Merge titles")
                SheetSummaryList(
                    list = {
                        item { RowGroupHeader("Titles") }
                        item { RowGroup { listOf("Frieren", "Sousou no Frieren").forEach { row { SettingsRow(it) } } } }
                    },
                    summary = {
                        item { RowGroupHeader("Result") }
                        item { RowGroup { row { SettingsRow("Name", subtitle = "Frieren") } } }
                    },
                    preview = {
                        item { RowGroupHeader("Chapters") }
                        item { RowGroup { repeat(4) { row { SettingsRow("Chapter ${4 - it}") } } } }
                    },
                )
            }
        }
    },
    window("list-with-details", "Things to pick from with details", "ListWithDetails") {
        BehindOverlay()
        Sheet({}, frame = ScreenFrame.ListDetail) {
            Column {
                SheetHeader("Translation engine")
                ListWithDetails(
                    list = {
                        RowList {
                            item {
                                RowGroup {
                                    row { ChoiceRow("DeepL", true, {}) }
                                    row { ChoiceRow("LibreTranslate", false, {}) }
                                }
                            }
                        }
                    },
                    details = { detailsBeside ->
                        if (detailsBeside) {
                            DetailsSheet("DeepL", {}, subtitle = "Translation engine") {
                                DetailsSection("Languages", "31 languages, Japanese and Korean among them.")
                            }
                        }
                    },
                )
            }
        }
    },
    window("full-screen-dialog", "FullScreenDialog", "FullScreenDialog") {
        BehindOverlay()
        FullScreenDialog({}) {
            Scaffold(topBar = { AppBar("Edit cover", navigateUp = {}) }) { padding ->
                Box(Modifier.fillMaxSize().padding(padding).padding(KatariTheme.spacing.l), Alignment.TopCenter) {
                    SampleCover(1, Modifier.width(KatariTheme.sizes.artworkLarge * 2))
                }
            }
        }
    },
    window("lock-screen", "LockScreen", "LockScreen") {
        BehindOverlay()
        LockScreen {
            Surface(Modifier.fillMaxSize(), container = SurfaceContainer.Background) {
                Column(
                    Modifier.fillMaxSize(),
                    Arrangement.spacedBy(KatariTheme.spacing.m, Alignment.CenterVertically),
                    Alignment.CenterHorizontally,
                ) {
                    Text("Katari is locked", role = TextRole.ScreenTitle)
                    Button("Unlock", {})
                }
            }
        }
    },
    window("picture-viewer", "PictureViewer", "PictureViewer") {
        BehindOverlay()
        PictureViewer(
            rememberSamplePicture(),
            "A drawn landscape",
            {},
            listOf(AppBar.Action("Share", MaterialSymbols.Rounded.Share, {})),
        )
    },
    window("web-page-dialog", "WebPageDialog", "WebPageDialog") {
        BehindOverlay()
        WebPageDialog({}, "Sign in", null, DialogAction("Cancel", {}), dismissOnClickOutside = true) { modifier ->
            Surface(modifier, container = SurfaceContainer.Highest) {
                Box(Modifier.fillMaxSize(), Alignment.Center) { Text("The web page") }
            }
        }
    },
    window("web-page-dialog-part", "WebPageDialog around a captcha", "WebPageDialog") {
        BehindOverlay()
        WebPageDialog(
            {},
            title = null,
            pageSize = DpSize(KatariTheme.sizes.readableWidth / 2, KatariTheme.spacing.xl * 3),
            dismiss = DialogAction("Cancel", {}),
            dismissOnClickOutside = true,
        ) { modifier ->
            Surface(modifier, container = SurfaceContainer.Highest) {
                Box(Modifier.fillMaxSize(), Alignment.Center) { Text("The captcha") }
            }
        }
    },
    window("floating-panel", "FloatingPanel beside what it is about", "FloatingPanel") {
        BehindOverlay()
        FloatingPanel(PanelPlace, Modifier.width(KatariTheme.sizes.readableWidth / 3)) {
            Column(Modifier.padding(KatariTheme.spacing.l), Arrangement.spacedBy(KatariTheme.spacing.s)) {
                Text("葬送", role = TextRole.SectionTitle)
                Text("Attending a funeral", role = TextRole.Body)
            }
        }
    },
    window("shortcut-list", "KeyboardShortcutsHost with its list open", "KeyboardShortcutsHost") {
        val shortcuts = remember { KeyboardShortcutRegistry() }
        KeyboardShortcutsHost(shortcuts) {
            BehindOverlay()
            KeyboardShortcutHandler(ScreenShortcuts.Search) {}
            LaunchedEffect(Unit) { shortcuts.showList() }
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
    window("context-menu", "Right-click menus", "ContextMenu", "ContextMenuBox") {
        Scaffold(topBar = { AppBar("Library") }) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                ContextMenuBox({ close -> DropdownMenuItem("Remove", close) }) {
                    SettingsRow("Right-click me", subtitle = "Opens at the pointer", onClick = {})
                }
                ContextMenu(Offset(160f, 240f), {}) {
                    DropdownMenuItem("Open in browser", {}, icon = MaterialSymbols.Rounded.Share)
                    DropdownMenuItem("Remove", {})
                }
            }
        }
    },
    window(
        "menu", "Menu",
        "DropdownMenu", "DropdownMenuItem", "CheckMenuItem", "RadioMenuItem", "NestedMenuItem", "DropdownMenuDivider",
        "OverflowMenu",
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
                    CheckMenuItem("Show badges", true, {}, supportingLabel = "Unread and downloaded")
                    CheckMenuItem("Show titles", false, {}, icon = MaterialSymbols.Rounded.TextFields)
                    DropdownMenuDivider()
                    RadioMenuItem("Newest first", true, {})
                    RadioMenuItem("Oldest first", false, {})
                    NestedMenuItem("Move to", icon = MaterialSymbols.Rounded.Folder) {}
                }
            }
        }
    },
    window("menu-problem", "Menu over a problem", "DropdownMenuProblem") {
        Box(Modifier.fillMaxSize().padding(KatariTheme.spacing.l)) {
            DropdownMenu(true, {}) {
                DropdownMenuProblem("HTTP 403, check website in WebView")
                DropdownMenuDivider()
                DropdownMenuItem("Retry", {}, icon = MaterialSymbols.Rounded.Refresh)
                DropdownMenuDivider()
                DropdownMenuProblem("For different reasons. Open the group to see each.", title = "2 of 5 failed")
                DropdownMenuDivider()
                DropdownMenuItem("Retry failed", {}, icon = MaterialSymbols.Rounded.Refresh)
            }
        }
    },
)

private object PanelPlace : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ) = IntOffset((windowSize.width - popupContentSize.width) / 2, windowSize.height / 2)
}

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

package app.katari.tools.uikitgallery.stories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.ArrowBack
import app.katari.icons.materialsymbols.automirroredrounded.FormatListBulleted
import app.katari.icons.materialsymbols.rounded.AutoAwesome
import app.katari.icons.materialsymbols.rounded.Close
import app.katari.icons.materialsymbols.rounded.Hd
import app.katari.icons.materialsymbols.rounded.Language
import app.katari.icons.materialsymbols.rounded.Menu
import app.katari.icons.materialsymbols.rounded.RestartAlt
import app.katari.icons.materialsymbols.rounded.Settings
import app.katari.icons.materialsymbols.rounded.Share
import app.katari.icons.materialsymbols.rounded.Speed
import app.katari.icons.materialsymbols.rounded.Subtitles
import app.katari.icons.materialsymbols.rounded.SwapHoriz
import app.katari.icons.materialsymbols.rounded.ZoomIn
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.MediaPlacementMarks
import app.katari.presentation.kit.content.OutlinedMediaText
import app.katari.presentation.kit.content.PageBackground
import app.katari.presentation.kit.content.PageCanvas
import app.katari.presentation.kit.content.PageFilterSwatch
import app.katari.presentation.kit.content.PageTextCover
import app.katari.presentation.kit.content.PageTextMarks
import app.katari.presentation.kit.content.PlacementGuide
import app.katari.presentation.kit.content.QrCode
import app.katari.presentation.kit.content.ReadingPageSample
import app.katari.presentation.kit.content.ScanFrame
import app.katari.presentation.kit.content.ScanFrameNote
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.content.VideoFrameSample
import app.katari.presentation.kit.control.DropTargetPanel
import app.katari.presentation.kit.control.MediaDirection
import app.katari.presentation.kit.control.MediaMarkedSpan
import app.katari.presentation.kit.control.MediaMarksLine
import app.katari.presentation.kit.control.MediaTimeline
import app.katari.presentation.kit.control.MediaTimelineReadout
import app.katari.presentation.kit.control.MediaVolumeControl
import app.katari.presentation.kit.gesture.InputGuide
import app.katari.presentation.kit.gesture.InputGuideHint
import app.katari.presentation.kit.gesture.RemotePointerArea
import app.katari.presentation.kit.gesture.RemotePointerTarget
import app.katari.presentation.kit.gesture.RemotePress
import app.katari.presentation.kit.gesture.TapZoneOverlay
import app.katari.presentation.kit.layout.FigureWithText
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.list.ChapterRow
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.RowGroupItem
import app.katari.presentation.kit.list.RowGroupPosition
import app.katari.presentation.kit.list.SelectRow
import app.katari.presentation.kit.list.SliderRow
import app.katari.presentation.kit.list.ToggleRow
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.AppBarActions
import app.katari.presentation.kit.navigation.MediaToolbar
import app.katari.presentation.kit.navigation.MediaToolbarButton
import app.katari.presentation.kit.navigation.ViewerPanel
import app.katari.presentation.kit.navigation.ViewerPanelArea
import app.katari.presentation.kit.navigation.ViewerPanelBackdrop
import app.katari.presentation.kit.navigation.ViewerPanelEdge
import app.katari.presentation.kit.navigation.ViewerStandIn
import app.katari.presentation.kit.progress.MediaLevelIndicator
import app.katari.presentation.kit.sheet.OverlayListDrawer
import app.katari.presentation.kit.sheet.ViewerSettingsPages
import app.katari.presentation.kit.sheet.ViewerSettingsPanel
import app.katari.presentation.kit.sheet.ViewerSettingsSubpage
import app.katari.presentation.kit.surface.EdgeTab
import app.katari.presentation.kit.surface.MediaBackdrop
import app.katari.presentation.kit.surface.OverlayCountdownPill
import app.katari.presentation.kit.surface.OverlayPanel
import app.katari.presentation.kit.surface.OverlayPill
import app.katari.presentation.kit.surface.OverlayReadout
import app.katari.presentation.kit.surface.OverlayStyle
import app.katari.presentation.kit.surface.OverlayToolRow
import app.katari.presentation.kit.surface.Pill
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.surface.TabEdge
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.ReadingPalette
import app.katari.presentation.kit.theme.TextRole
import app.katari.presentation.kit.theme.VideoViewerTheme
import app.katari.tools.uikitgallery.story.Specimen
import app.katari.tools.uikitgallery.story.specimens
import app.katari.tools.uikitgallery.story.window

internal val MediaStories = listOf(
    specimens(
        "overlays",
        "Pills and panels over media",
        "OverlayPill", "OverlayPanel", "OverlayCountdownPill", "OverlayToolRow", "SidePanel", "OutlinedMediaText",
        "OverlayReadout", "MediaLevelIndicator", "MediaScrim", "MediaBackdrop",
    ) {
        OverlayStyle.entries.forEach { style ->
            Specimen("$style") {
                OverMedia {
                    Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s)) {
                        OverlayPill(style = style, onClick = {}) { PillText() }
                        OverlayPanel(style = style) {
                            OverlayToolRow(SamplePanelActions, end = {
                                IconButton(MaterialSymbols.Rounded.Close, "Close", {})
                            }) {
                                Text("Japanese to English", role = TextRole.Label)
                            }
                        }
                    }
                }
            }
        }
        Specimen("OverlayReadout") {
            OverMedia {
                OverlayReadout {
                    Column(Modifier.padding(KatariTheme.spacing.m)) {
                        SampleReadout.forEach { (name, value) ->
                            Row(horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s)) {
                                Text(name, role = TextRole.Caption, tone = ContentTone.OnMediaVariant)
                                Text(value, role = TextRole.Caption)
                            }
                        }
                    }
                }
            }
        }
        Specimen("MediaBackdrop, with a preview and without") {
            Row(horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s)) {
                val half = Modifier.weight(1f).aspectRatio(16f / 9f)
                Box(half) { MediaBackdrop(Modifier.fillMaxSize()) { SampleArt(1, it) } }
                Box(half) { MediaBackdrop(Modifier.fillMaxSize()) }
            }
        }
        Specimen("OverlayCountdownPill, OutlinedMediaText, MediaLevelIndicator") {
            OverMedia {
                Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s)) {
                    OverlayCountdownPill({ 0.6f }, {}, {}, "Dismiss") { PillText() }
                    OutlinedMediaText("12 / 48", icon = MaterialSymbols.Rounded.AutoAwesome)
                    MediaLevelIndicator(0.6f)
                }
            }
        }
    },
    specimens(
        "player-controls",
        "Player controls",
        "MediaTimeline", "MediaTimelineReadout", "MediaMarksLine", "MediaVolumeControl", "MediaToolbar",
        "MediaToolbarButton", "ViewerPanel", "VideoViewerTheme", "VideoFrameSample",
    ) {
        Specimen("ViewerPanel over Pages, top and bottom", bleeds = true) {
            SampleViewerPanels(ViewerPanelBackdrop.Pages)
        }
        Specimen("ViewerPanel over Video, top and bottom, in the VideoViewerTheme", bleeds = true) {
            VideoViewerTheme { SampleViewerPanels(ViewerPanelBackdrop.Video) }
        }
        Specimen("Controls straight over video") { OverMedia { Column { SamplePlayerControls() } } }
        Specimen("MediaTimeline: compact, waiting, disabled") {
            OverMedia {
                Column {
                    MediaTimeline(0.3f, 0.5f, false, {}, {}, {}, compact = true)
                    MediaTimeline(0.3f, 0.5f, false, {}, {}, {}, waiting = true)
                    MediaTimeline(0.3f, 0.5f, false, {}, {}, {}, enabled = false)
                }
            }
        }
        Specimen("MediaTimelineReadout of a seek") {
            OverMedia {
                MediaTimelineReadout(
                    0.6f,
                    0.7f,
                    Modifier.padding(top = KatariTheme.spacing.xxl * 2),
                    markedSpans = listOf(MediaMarkedSpan(0.05f, 0.12f)),
                    previewAt = 0.6f,
                    preview = { Pill("14:12", container = SurfaceContainer.MediaScrim) },
                )
            }
        }
        Specimen("MediaVolumeControl: louder than recorded, muted") {
            OverMedia {
                Column {
                    MediaVolumeControl(130, 200, 100, muted = false, onLevelChange = {}, onToggleMute = {})
                    MediaVolumeControl(60, 100, null, muted = true, onLevelChange = {}, onToggleMute = {})
                }
            }
        }
        Specimen("MediaMarksLine") {
            MediaMarksLine(listOf(MediaMarkedSpan(0.05f, 0.12f)), setAside = listOf(MediaMarkedSpan(0.9f, 1f)))
        }
    },
    specimens(
        "reader-pieces",
        "Reader pieces",
        "PageCanvas", "ReadingPageSample", "PageFilterSwatch", "PageTextMarks", "QrCode", "ScanFrame", "EdgeTab",
        "MediaPlacementMarks", "TapZoneOverlay", "FigureWithText", "DropTargetPanel",
    ) {
        Specimen("ReadingPageSample") {
            Row(horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s)) {
                listOf(ReadingPalette.Paper, ReadingPalette.Dusk, ReadingPalette.Ink).forEach {
                    ReadingPageSample(it, "It was a bright cold day in April.", Modifier.weight(1f))
                }
            }
        }
        Specimen("PageCanvas: automatic, inverted on black, grey pages") {
            Row(horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s)) {
                PageCanvas(PageBackground.Automatic, false, false, Modifier.weight(1f)) { SamplePage() }
                PageCanvas(PageBackground.Black, false, true, Modifier.weight(1f)) { SamplePage() }
                PageCanvas(PageBackground.White, true, false, Modifier.weight(1f)) { SamplePage() }
            }
        }
        Specimen(
            "PageTextMarks: found, picked, translated; a narrow, a crowded, an unspaced and two overlapping texts",
        ) {
            Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
                SampleArt(4)
                PageTextMarks(
                    regions = listOf(Rect(40f, 40f, 240f, 120f), Rect(40f, 160f, 240f, 240f)),
                    highlighted = Rect(40f, 160f, 240f, 240f),
                    covers = SampleTranslations,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Specimen("EdgeTab at the end, MediaPlacementMarks around a caption being moved") {
            Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
                SampleArt(3)
                MediaPlacementMarks(
                    Rect(120f, 160f, 520f, 240f),
                    true,
                    listOf(SampleGuide),
                    "Drag to move",
                    Modifier.fillMaxSize(),
                )
                EdgeTab(TabEdge.End, {}, Modifier.align(Alignment.CenterEnd)) {
                    Icon(MaterialSymbols.Rounded.Settings, "Tools")
                }
            }
        }
        Specimen("PageFilterSwatch at the end of a toggle", bleeds = true) {
            RowGroup {
                row {
                    ToggleRow("Colour filter", true, {
                    }, preview = {
                        PageFilterSwatch(FAINT_RED, BlendMode.SrcOver)
                    })
                }
            }
        }
        Specimen("QrCode with its words") {
            FigureWithText({ QrCode("https://katari.app/link/ABCD", "Link code") }) {
                Text("Scan this with your phone", role = TextRole.SectionTitle)
                Text("KTR-4821", role = TextRole.TypedCode)
            }
        }
        Specimen("ScanFrame waiting for a permission") {
            ScanFrame(note = ScanFrameNote("Katari needs the camera to scan the code", "Allow"))
        }
        Specimen("TapZoneOverlay") {
            Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
                SampleArt(2)
                TapZoneOverlay(SampleTapZones, visible = true)
            }
        }
        Specimen("DropTargetPanel: waiting, taking, refusing") {
            Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s)) {
                DropTargetPanel(false, true) { Text("Drop titles here") }
                DropTargetPanel(true, true) { Text("Drop titles here") }
                DropTargetPanel(true, false) { Text("Can't go here") }
            }
        }
    },
    window("viewer-settings", "ViewerSettingsPanel", "ViewerSettingsPanel", "ViewerSettingsPages", "OverlayDrawer") {
        SampleArt(1)
        ViewerSettingsPanel(true, {}) {
            ViewerSettingsPages("This series", ReaderTab.entries, { it.name }) {
                RowGroup {
                    row { ToggleRow("Crop borders", true, {}) }
                    row { SliderRow("Page gap", 2, 0..5, {}) }
                    row { SelectRow("Rotation", listOf("Follow system", "Portrait"), 0, {}) }
                }
            }
        }
    },
    window("viewer-settings-page", "ViewerSettingsPanel with a page open", "ViewerSettingsPages") {
        SampleArt(1)
        ViewerSettingsPanel(true, {}) {
            val page = ViewerSettingsSubpage(
                title = "Change source",
                onBack = {},
                actions = { IconButton(MaterialSymbols.Rounded.RestartAlt, "Reset", {}) },
            ) {
                RowGroup {
                    row { SelectRow("Server", listOf("Automatic", "Second"), 0, {}) }
                }
            }
            ViewerSettingsPages("This series", ReaderTab.entries, { it.name }, subpage = page) {}
        }
    },
    window("viewer-stand-in", "A viewer with no picture yet", "ViewerStandIn", "ViewerPanelArea") {
        ViewerStandIn(Modifier.fillMaxSize()) {
            Text("Asking the source", Modifier.align(Alignment.Center), role = TextRole.SectionTitle)
            Box(Modifier.align(Alignment.TopCenter)) {
                ViewerPanelArea(ViewerPanelEdge.Top) {
                    IconButton(MaterialSymbols.AutoMirroredRounded.ArrowBack, "Back", {})
                }
            }
            Box(Modifier.align(Alignment.BottomCenter)) {
                ViewerPanelArea(ViewerPanelEdge.Bottom) {
                    OverlayPill(Modifier.align(Alignment.End), onClick = {}) { PillText() }
                }
            }
        }
    },
    window("list-drawer", "OverlayListDrawer", "OverlayListDrawer", "OverlayDrawerHeader") {
        SampleArt(3)
        OverlayListDrawer(true, "Chapters", MaterialSymbols.AutoMirroredRounded.FormatListBulleted, "Close", {}) {
            RowList {
                items(20) { index ->
                    RowGroupItem(RowGroupPosition.of(index, 20), selected = index == 2, done = index > 2) {
                        ChapterRow("Chapter ${40 - index}", index > 2, false, {}, date = "Today")
                    }
                }
            }
        }
    },
    window("input-guide", "InputGuide", "InputGuide") {
        SampleArt(4)
        InputGuide(
            listOf(
                InputGuideHint(
                    MaterialSymbols.Rounded.SwapHoriz,
                    "Turn pages",
                    listOf("Swipe sideways", "Or tap an edge"),
                ),
                InputGuideHint(MaterialSymbols.Rounded.Menu, "Show the controls", listOf("Tap the middle")),
                InputGuideHint(MaterialSymbols.Rounded.ZoomIn, "Zoom", listOf("Pinch, or tap twice")),
            ),
            {},
        )
    },
    window("remote-pointer", "RemotePointerArea over a page", "RemotePointerArea") {
        val page = remember {
            object : RemotePointerTarget {
                override val isAtTop = true
                override fun press(step: RemotePress, at: Offset) = Unit
                override fun drag(at: Offset) = Unit
                override fun scroll(at: Offset, by: Offset) = Unit
            }
        }
        RemotePointerArea(page, Modifier.fillMaxSize()) { SampleArt(2) }
    },
)

private enum class ReaderTab { Page, Filter, Text }

private val SamplePanelActions = listOf(
    AppBar.Action("Languages", MaterialSymbols.Rounded.Language, {}),
    AppBar.Action("Settings", MaterialSymbols.Rounded.Settings, {}),
    AppBar.OverflowAction("Share", {}, MaterialSymbols.Rounded.Share),
)

@Composable
private fun OverMedia(content: @Composable () -> Unit) {
    VideoFrameSample { Box(Modifier.align(Alignment.Center).padding(KatariTheme.spacing.m)) { content() } }
}

private val SampleReadout = listOf("Picture" to "1920×1080 · 23.976 fps", "Buffer" to "48 s")

@Composable
private fun PillText() {
    Row(Modifier.padding(horizontal = KatariTheme.spacing.m, vertical = KatariTheme.spacing.s)) {
        Text("Skip intro", role = TextRole.Label)
    }
}

@Composable
private fun PlaybackTime(time: String) {
    Text(
        time,
        Modifier.padding(horizontal = KatariTheme.spacing.m),
        role = TextRole.Label,
        tone = ContentTone.OnMedia,
    )
}

@Composable
private fun SamplePage() {
    Box(Modifier.fillMaxWidth().aspectRatio(1f).padding(KatariTheme.spacing.l)) { SampleArt(2) }
}

@Composable
private fun SampleViewerPanels(backdrop: ViewerPanelBackdrop) {
    Box(Modifier.fillMaxWidth().height(KatariTheme.sizes.artworkLarge * 5)) {
        SampleArt(1)
        Box(Modifier.align(Alignment.TopCenter)) {
            ViewerPanel(ViewerPanelEdge.Top, backdrop) {
                AppBar(
                    "Frieren",
                    subtitle = "Episode 4 – The Land Where Souls Rest",
                    navigateUp = {},
                    actions = { AppBarActions(SamplePanelActions) },
                )
            }
        }
        Box(Modifier.align(Alignment.BottomCenter)) {
            ViewerPanel(ViewerPanelEdge.Bottom, backdrop) { SamplePlayerControls() }
        }
    }
}

@Composable
private fun SamplePlayerControls() {
    MediaDirection {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PlaybackTime("11:04")
            MediaTimeline(
                0.45f, 0.6f, false, {}, {}, {}, Modifier.weight(1f),
                segmentBoundaries = listOf(0.2f, 0.7f), markedSpans = listOf(MediaMarkedSpan(0.05f, 0.12f)),
            )
            PlaybackTime("24:10")
        }
    }
    MediaToolbar(Modifier.fillMaxWidth()) {
        MediaToolbarButton(MaterialSymbols.Rounded.Speed, "1.25×", {}, "Speed")
        MediaToolbarButton(MaterialSymbols.Rounded.Subtitles, "English", {}, "Subtitles")
        MediaToolbarButton(MaterialSymbols.Rounded.Hd, "1080p", {}, "Quality")
        MediaToolbarButton(MaterialSymbols.Rounded.Settings, "Settings", {}, "Settings")
    }
}

private const val FAINT_RED = 0x55FF0000

private const val WHITE = 0xFFFFFFFF.toInt()

private val SampleTranslations = listOf(
    PageTextCover(Rect(320f, 40f, 640f, 160f), "Where did everyone go?", WHITE),
    PageTextCover(Rect(660f, 40f, 710f, 280f), "Unquestionably!", WHITE),
    PageTextCover(Rect(320f, 180f, 400f, 220f), "They all went home while you were asleep, one by one.", WHITE),
    PageTextCover(Rect(420f, 180f, 640f, 280f), "大家都到哪里去了?", WHITE),
    PageTextCover(Rect(40f, 270f, 170f, 370f), "Tell the others.", WHITE),
    PageTextCover(Rect(160f, 290f, 300f, 400f), "What happened?", WHITE),
)

private val SampleGuide =
    PlacementGuide(vertical = true, at = 320f, from = 0f, to = 400f, label = "Middle", reached = true)

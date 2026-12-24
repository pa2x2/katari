package app.katari.tools.uikitgallery.stories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.KeyboardArrowLeft
import app.katari.icons.materialsymbols.automirroredrounded.KeyboardArrowRight
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.content.LibraryMetrics
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.field.SearchField
import app.katari.presentation.kit.layout.CollapsingHeaderPages
import app.katari.presentation.kit.layout.CollapsingHeaderState
import app.katari.presentation.kit.layout.CoverGrid
import app.katari.presentation.kit.layout.FramedContent
import app.katari.presentation.kit.layout.FramedScrollColumn
import app.katari.presentation.kit.layout.PanelBesideMedia
import app.katari.presentation.kit.layout.RowGridColumn
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.layout.RowListHeader
import app.katari.presentation.kit.layout.ScreenFrame
import app.katari.presentation.kit.layout.ScrollbarFrame
import app.katari.presentation.kit.layout.coverGridCells
import app.katari.presentation.kit.layout.plus
import app.katari.presentation.kit.layout.rememberCollapsingHeaderState
import app.katari.presentation.kit.list.CheckRow
import app.katari.presentation.kit.list.CoverRow
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.FloatingToolbar
import app.katari.presentation.kit.navigation.FloatingToolbarBox
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.navigation.Tab
import app.katari.presentation.kit.navigation.TabRow
import app.katari.presentation.kit.surface.OverlayPill
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.surface.background
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.tools.uikitgallery.story.window
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import tachiyomi.domain.library.model.CoverSize

internal val LayoutStories = listOf(
    window("row-list-header", "A search field above a list", "RowListHeader") {
        Scaffold(topBar = { AppBar("Languages", navigateUp = {}) }) { padding ->
            Column(Modifier.padding(top = padding.calculateTopPadding())) {
                RowListHeader {
                    SearchField("", {
                    }, "Search languages", Modifier.fillMaxWidth().padding(KatariTheme.spacing.contentInset))
                }
                RowList {
                    item {
                        RowGroup {
                            listOf("English", "Japanese", "Korean", "Polish").forEach {
                                row { CheckRow(it, false, {}) }
                            }
                        }
                    }
                }
            }
        }
    },
    window("row-grid-column", "Rows drawn by a grid", "RowGridColumn") {
        Scaffold(topBar = { AppBar("Library") }) { padding ->
            RowGridColumn(padding) { columns, rowPadding ->
                CoverGrid(columns, contentPadding = rowPadding) {
                    items(TITLES.size) { index ->
                        CoverRow({
                            SampleCover(index)
                        }, onClick = {}) { Text(TITLES[index], role = TextRole.ItemTitle) }
                    }
                }
            }
        }
    },
    window("scrollbar-frame", "ScrollbarFrame, over a scrolled grid", "ScrollbarFrame") {
        val state = rememberLazyGridState(initialFirstVisibleItemIndex = 12)
        Scaffold(frame = ScreenFrame.Covers, topBar = { AppBar("Library") }) { padding ->
            ScrollbarFrame(state, padding) {
                CoverGrid(
                    coverGridCells(CoverSize.Medium, wideCovers = false),
                    state = state,
                    contentPadding = padding + PaddingValues(horizontal = KatariTheme.spacing.contentInset),
                    verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
                    horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
                ) { items(COVERS) { SampleCover(it) } }
            }
        }
    },
    window("framed-content", "One column inside the screen's frame", "FramedContent", "FramedScrollColumn") {
        Scaffold(topBar = { AppBar("Source", navigateUp = {}) }) { padding ->
            FramedScrollColumn(Modifier.fillMaxSize(), contentPadding = padding) {
                Text(
                    "FramedScrollColumn keeps text and buttons in line with the title above and lets the rest scroll.",
                    Modifier.padding(KatariTheme.spacing.l),
                    role = TextRole.Body,
                )
            }
            FramedContent(Modifier.fillMaxSize(), Alignment.BottomCenter) {
                Button("A button over it, in FramedContent", {}, Modifier.padding(KatariTheme.spacing.l))
            }
        }
    },
    window("panel-beside-media", "Controls beside a tall picture", "PanelBesideMedia") {
        PanelBesideMedia(
            KatariTheme.sizes.readableWidth / 2,
            Modifier.fillMaxSize().background(SurfaceContainer.Background),
            panel = {
                Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m)) {
                    Text("Frieren", role = TextRole.ScreenTitle)
                    Text("The picture leaves room at its side", role = TextRole.Supporting)
                    Button("Open", {})
                }
            },
        ) { panelRoom ->
            Box(Modifier.fillMaxSize(), Alignment.Center) {
                SampleArt(1, Modifier.width(KatariTheme.sizes.readableWidth / 2))
                if (panelRoom == null) {
                    OverlayPill { Text("No room beside it, so it goes over", Modifier.padding(KatariTheme.spacing.m)) }
                }
            }
        }
    },
    window("floating-toolbar-box", "A toolbar over a grid", "FloatingToolbarBox") {
        Scaffold(frame = ScreenFrame.Covers, topBar = { AppBar("Feeds") }) { padding ->
            FloatingToolbarBox(
                padding.calculateBottomPadding(),
                toolbar = {
                    FloatingToolbar {
                        IconButton(MaterialSymbols.AutoMirroredRounded.KeyboardArrowLeft, "Back", {})
                        Text("Popular", role = TextRole.Label)
                        IconButton(MaterialSymbols.AutoMirroredRounded.KeyboardArrowRight, "Next", {})
                    }
                },
            ) { toolbarPadding ->
                CoverGrid(
                    coverGridCells(CoverSize.Medium, wideCovers = false),
                    contentPadding =
                    padding + toolbarPadding + PaddingValues(horizontal = KatariTheme.spacing.contentInset),
                    verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
                    horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
                ) { items(COVERS) { SampleCover(it) } }
            }
        }
    },
    window("collapsing-header-pages", "Tabs under a header that scrolls away", "CollapsingHeaderPages") {
        CoverOverTabs(rememberCollapsingHeaderState())
    },
    window("collapsing-header-pages-scrolled", "The same, scrolled down", "CollapsingHeaderPages") {
        val header = rememberCollapsingHeaderState()
        LaunchedEffect(header) {
            // The header's height, which it scrolls by, is known once it has been laid out
            val _ = snapshotFlow { header.remainingPx }.first { it > 0f }
            header.collapse()
        }
        CoverOverTabs(header)
    },
)

@Composable
private fun CoverOverTabs(header: CollapsingHeaderState) {
    val pager = rememberPagerState { TABS.size }
    val lists = TABS.map { rememberLazyListState() }
    val scope = rememberCoroutineScope()
    Scaffold(topBar = { AppBar("Frieren", navigateUp = {}) }) { padding ->
        CollapsingHeaderPages(
            state = header,
            pagerState = pager,
            pageScroll = lists::get,
            topPadding = padding.calculateTopPadding(),
            bottomPadding = padding.calculateBottomPadding(),
            header = {
                Column(
                    Modifier.padding(top = padding.calculateTopPadding()).padding(KatariTheme.spacing.contentInset),
                    Arrangement.spacedBy(KatariTheme.spacing.s),
                ) {
                    SampleCover(1, Modifier.width(LibraryMetrics.rowStill.width))
                    Text("Frieren: Beyond Journey's End", role = TextRole.DetailTitle)
                    Text("Kanehito Yamada, Tsukasa Abe", role = TextRole.Body)
                }
            },
            tabs = {
                TabRow {
                    TABS.forEachIndexed { index, title ->
                        Tab(title, pager.currentPage == index, { scope.launch { pager.animateScrollToPage(index) } })
                    }
                }
            },
        ) { page ->
            RowList(state = lists[page]) {
                item { RowGroup { repeat(COVERS) { row { CheckRow("${TABS[page]}, row ${it + 1}", false, {}) } } } }
            }
        }
    }
}

private val TABS = listOf("Chapters", "About")

private val TITLES = listOf("Frieren", "Vinland Saga", "Dungeon Meshi", "Pluto", "Mushishi")
private const val COVERS = 60

package app.katari.tools.uikitgallery.stories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.CompareArrows
import app.katari.icons.materialsymbols.automirroredrounded.KeyboardArrowLeft
import app.katari.icons.materialsymbols.automirroredrounded.KeyboardArrowRight
import app.katari.icons.materialsymbols.automirroredrounded.Label
import app.katari.icons.materialsymbols.rounded.AutoStories
import app.katari.icons.materialsymbols.rounded.CloudDone
import app.katari.icons.materialsymbols.rounded.CollectionsBookmark
import app.katari.icons.materialsymbols.rounded.Delete
import app.katari.icons.materialsymbols.rounded.DoneAll
import app.katari.icons.materialsymbols.rounded.Download
import app.katari.icons.materialsymbols.rounded.Explore
import app.katari.icons.materialsymbols.rounded.FiberNew
import app.katari.icons.materialsymbols.rounded.FilterList
import app.katari.icons.materialsymbols.rounded.Menu
import app.katari.icons.materialsymbols.rounded.Newsmode
import app.katari.icons.materialsymbols.rounded.Refresh
import app.katari.icons.materialsymbols.rounded.RemoveDone
import app.katari.icons.materialsymbols.rounded.Settings
import app.katari.icons.materialsymbols.rounded.Star
import app.katari.icons.materialsymbols.roundedfilled.PlayArrow
import app.katari.presentation.kit.button.ButtonBadge
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.button.FloatingActionButton
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.chip.ChipRow
import app.katari.presentation.kit.chip.FilterChip
import app.katari.presentation.kit.content.Badge
import app.katari.presentation.kit.content.BadgeTone
import app.katari.presentation.kit.content.BadgedBox
import app.katari.presentation.kit.content.CoverBadges
import app.katari.presentation.kit.content.FactLines
import app.katari.presentation.kit.content.Figure
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.NotificationBadge
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.layout.CoverGrid
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.layout.ScreenFrame
import app.katari.presentation.kit.layout.coverGridCells
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.mascot.PonSpeech
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.AppBarActions
import app.katari.presentation.kit.navigation.AppBarAvatarButton
import app.katari.presentation.kit.navigation.AppBarExtension
import app.katari.presentation.kit.navigation.AppBarTitle
import app.katari.presentation.kit.navigation.BottomActionBar
import app.katari.presentation.kit.navigation.DockPlacement
import app.katari.presentation.kit.navigation.FloatingDock
import app.katari.presentation.kit.navigation.FloatingDockHost
import app.katari.presentation.kit.navigation.FloatingDockItem
import app.katari.presentation.kit.navigation.FloatingToolbar
import app.katari.presentation.kit.navigation.IndexRail
import app.katari.presentation.kit.navigation.LazyTabRow
import app.katari.presentation.kit.navigation.PageDots
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.navigation.ScreenAction
import app.katari.presentation.kit.navigation.SearchAppBar
import app.katari.presentation.kit.navigation.SearchToolbar
import app.katari.presentation.kit.navigation.SelectionActionBar
import app.katari.presentation.kit.navigation.Sidebar
import app.katari.presentation.kit.navigation.SidebarFootButton
import app.katari.presentation.kit.navigation.SidebarItem
import app.katari.presentation.kit.navigation.SidebarSectionLabel
import app.katari.presentation.kit.navigation.SidebarSubItem
import app.katari.presentation.kit.navigation.Tab
import app.katari.presentation.kit.navigation.TabRow
import app.katari.presentation.kit.navigation.searchAppBarAction
import app.katari.presentation.kit.pager.ScreenPager
import app.katari.presentation.kit.pager.rememberScreenPagerState
import app.katari.presentation.kit.refresh.refreshAppBarAction
import app.katari.presentation.kit.selection.ItemAction
import app.katari.presentation.kit.selection.SelectionActions
import app.katari.presentation.kit.surface.Avatar
import app.katari.presentation.kit.surface.AvatarSize
import app.katari.presentation.kit.surface.CoverCell
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.presentation.kit.window.currentWindowLayout
import app.katari.tools.uikitgallery.story.Specimen
import app.katari.tools.uikitgallery.story.specimens
import app.katari.tools.uikitgallery.story.window
import tachiyomi.domain.library.model.CoverSize

private val SampleActions = listOf(
    AppBar.Action("Filter", MaterialSymbols.Rounded.FilterList, {}, badge = ButtonBadge.Count(2)),
    AppBar.Action("Refresh", MaterialSymbols.Rounded.Refresh, {}),
    AppBar.OverflowAction("Settings", {}, MaterialSymbols.Rounded.Settings),
)

internal val NavigationStories = listOf(
    specimens(
        "app-bars",
        "App bars",
        "AppBar", "AppBarTitle", "UpButton", "AppBarActions", "AppBarAvatarButton", "AppBarExtension", "SearchAppBar",
        "SearchToolbar", "searchAppBarAction", "refreshAppBarAction",
    ) {
        Specimen("A title, with a subtitle, a long one", bleeds = true) {
            AppBar("Settings", navigateUp = {})
            AppBar("Downloads", subtitle = "12 left", navigateUp = {}, actions = { AppBarActions(SampleActions) })
            AppBar(
                "That Time I Got Reincarnated as a Slime: Trinity in Tempest",
                navigateUp = {},
                actions = { AppBarActions(SampleActions) },
            )
        }
        Specimen("Action mode", bleeds = true) {
            AppBar("Library", actionModeCounter = 3, actionModeActions = { AppBarActions(SampleActions) })
        }
        Specimen("SearchAppBar, at rest and searching", bleeds = true) {
            SearchAppBar("Library", null, {}, "Search your library", actions = {
                AppBarActions(SampleActions)
                AppBarAvatarButton("Mina", {}) { Avatar(3, AvatarSize.Bar) }
            })
            SearchAppBar("Library", "frieren", {}, "Search your library", actions = { AppBarActions(SampleActions) })
        }
        Specimen("SearchAppBar, with little room for its placeholder, and without actions", bleeds = true) {
            Box(Modifier.width(KatariTheme.sizes.readableWidth * 0.44f)) {
                SearchAppBar("Browse", null, {}, "Search all sources", actions = {
                    AppBarActions(SampleActions.take(1))
                    AppBarAvatarButton("Mina", {}) { Avatar(3, AvatarSize.Bar) }
                })
            }
            SearchAppBar("Browse", null, {}, "Search all sources")
        }
        Specimen("SearchToolbar, at rest with its action and refresh, with matches", bleeds = true) {
            SearchToolbar(null, {}, titleContent = { AppBarTitle("Extensions") }, navigateUp = {}, actions = {
                AppBarActions(listOf(searchAppBarAction {}, refreshAppBarAction({})))
            })
            SearchToolbar("rabbit", {}, matchCounter = "3 of 18", onStepMatch = {})
        }
        Specimen("AppBarExtension", bleeds = true) {
            AppBar("Updates")
            AppBarExtension {
                ChipRow(wrap = false) {
                    listOf("Unread", "Manga", "Anime").forEach {
                        FilterChip(
                            it,
                            it == "Unread",
                            {},
                        )
                    }
                }
            }
        }
    },
    specimens("tabs", "Tabs and dots", "TabRow", "LazyTabRow", "Tab", "PageDots", "IndexRail") {
        Specimen("TabRow, fitting and scrolling", bleeds = true) {
            TabRow { listOf("Sources", "Extensions", "Migrate").forEach { Tab(it, it == "Sources", {}) } }
            TabRow {
                listOf("General", "Reading mode", "Colour filter", "Text and translation", "Upscaling").forEach {
                    Tab(
                        it,
                        it == "Reading mode",
                        {},
                    )
                }
            }
        }
        Specimen("LazyTabRow with counts", bleeds = true) {
            val categories = listOf("Reading", "Plan to read", "On hold", "Completed", "Dropped")
            LazyTabRow(categories.size, 1) { Tab(categories[it], it == 1, {}, count = (it + 1) * 17) }
        }
        listOf(3, 6).forEach { Specimen("PageDots, $it") { PageDots(it, 1, "Page 2 of $it") } }
        Specimen("IndexRail") {
            Box(Modifier.height(KatariTheme.sizes.artworkLarge * 4)) {
                IndexRail(('A'..'Z').map(Char::toString), 4, {})
            }
        }
    },
    specimens(
        "docks",
        "Docks and toolbars",
        "FloatingDock", "FloatingDockItem", "FloatingToolbar", "SelectionActionBar",
        "BottomActionBar", "Sidebar", "SidebarItem", "SidebarSubItem", "SidebarSectionLabel", "SidebarFootButton",
    ) {
        Specimen("FloatingDock at the bottom", bleeds = true) { SampleDock(DockPlacement.Bottom) }
        Specimen("FloatingDock at the side", bleeds = true) { SampleDock(DockPlacement.Side) }
        Specimen("FloatingToolbar") {
            FloatingToolbar {
                IconButton(MaterialSymbols.AutoMirroredRounded.KeyboardArrowLeft, "Back", {})
                Text("Popular", role = TextRole.Label)
                IconButton(MaterialSymbols.AutoMirroredRounded.KeyboardArrowRight, "Next", {})
            }
        }
        Specimen("SelectionActionBar", bleeds = true) { SelectionActionBar(visible = true, SampleSelection) }
        Specimen("SelectionActionBar with the details of what is selected", bleeds = true) {
            SelectionActionBar(visible = true, SampleSelection, details = {
                Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m)) {
                    Text("The Fifth Branch", role = TextRole.SheetTitle)
                    FactLines(listOf(Figure("31 Dec 2026", "Released"), Figure("about 8m", "Reading time")))
                }
            })
        }
        Specimen("BottomActionBar", bleeds = true) {
            BottomActionBar(
                "Unsaved changes",
                listOf(ScreenAction("Discard", {}, ButtonStyle.Text), ScreenAction("Save", {})),
            )
        }
        Specimen("Sidebar, with a name of two lines") {
            Box(Modifier.height(KatariTheme.sizes.artworkLarge * 8)) { SampleSidebar() }
        }
        Specimen("Sidebar where Pon says something, and one too short for it") {
            Box(Modifier.height(KatariTheme.sizes.artworkLarge * 12)) { SampleSidebar(SamplePonSpeech) }
            Box(Modifier.height(KatariTheme.sizes.artworkLarge * 8)) { SampleSidebar(SamplePonSpeech) }
        }
    },
    window(
        "home",
        "A home tab with the dock",
        "FloatingDockHost",
        "Scaffold",
        "LazyTabRow",
        "CoverGrid",
        "coverGridCells",
    ) {
        val wide = currentWindowLayout()
        val placement = when {
            wide.usesSidebar -> DockPlacement.Sidebar
            wide.usesSideNavigation -> DockPlacement.Side
            else -> DockPlacement.Bottom
        }
        FloatingDockHost(
            dockVisible = true,
            dock = { if (placement == DockPlacement.Sidebar) SampleSidebar() else SampleDock(placement) },
            placement = placement,
        ) {
            Scaffold(
                frame = ScreenFrame.Covers,
                topBar = {
                    SearchAppBar("Library", null, {}, "Search your library", actions = { AppBarActions(SampleActions) })
                },
                floatingActionButton = { FloatingActionButton("Resume", MaterialSymbols.RoundedFilled.PlayArrow, {}) },
            ) { padding ->
                CoverGrid(coverGridCells(CoverSize.Medium), contentPadding = padding, fastScroll = true) {
                    items(SAMPLE_COVERS) { index ->
                        CoverCell("Title ${index + 1}", {}, selected = index == 1) {
                            Column {
                                Box {
                                    SampleCover(index)
                                    CoverBadges(start = {
                                        Badge("${index * 3 + 1}", tone = BadgeTone.Primary)
                                    }, end = { Badge("EN") })
                                }
                                Text("Title ${index + 1}, with a longer name", role = TextRole.CoverTitle, maxLines = 2)
                            }
                        }
                    }
                }
            }
        }
    },
    window("screen-pager", "Screens to swipe between, over the dock", "ScreenPager", "FloatingDockHost") {
        val screens = Destinations.map { (name) -> name }
        var open by remember { mutableStateOf(screens[1]) }
        val pager = rememberScreenPagerState(screens, open)
        FloatingDockHost(
            dockVisible = true,
            dock = { SampleDock(DockPlacement.Bottom, pager.markedScreen, onSelect = { open = it }) },
        ) {
            ScreenPager(pager, open, onSwipedTo = { open = it }, swipeable = true) { name, _ ->
                Scaffold(topBar = { AppBar(name) }) { padding ->
                    RowList(contentPadding = padding) { items(SAMPLE_COVERS) { SettingsRow("$name, row ${it + 1}") } }
                }
            }
        }
    },
)

private val SampleSelection = SelectionActions(
    listOf(
        ItemAction("Categories", MaterialSymbols.AutoMirroredRounded.Label),
        ItemAction("Mark as read", MaterialSymbols.Rounded.DoneAll),
        ItemAction("Mark as unread", MaterialSymbols.Rounded.RemoveDone),
        ItemAction("Download", MaterialSymbols.Rounded.Download),
        ItemAction("Delete", MaterialSymbols.Rounded.Delete),
    ),
    overflow = listOf(listOf(ItemAction("Migrate", MaterialSymbols.AutoMirroredRounded.CompareArrows))),
)

private val Destinations = listOf(
    "Library" to MaterialSymbols.Rounded.CollectionsBookmark,
    "Updates" to MaterialSymbols.Rounded.FiberNew,
    "Feeds" to MaterialSymbols.Rounded.Newsmode,
    "Browse" to MaterialSymbols.Rounded.Explore,
    "More" to MaterialSymbols.Rounded.Menu,
)

@Composable
private fun SampleDock(placement: DockPlacement, selected: String = "Updates", onSelect: (String) -> Unit = {}) {
    FloatingDock(placement = placement) {
        Destinations.forEach { (name, icon) ->
            FloatingDockItem(name == selected, { onSelect(name) }, name, icon = {
                BadgedBox({ if (name == "Browse") NotificationBadge(count = 4) }) { Icon(icon, name) }
            })
        }
    }
}

@Composable
private fun SampleSidebar(speech: PonSpeech? = null) {
    Sidebar(
        "Katari",
        rememberVectorPainter(MaterialSymbols.Rounded.AutoStories),
        foot = {
            SidebarFootButton("Mina", {
            }, avatar = {
                Avatar(3, AvatarSize.Row)
            }, status = "Synced", statusIcon = MaterialSymbols.Rounded.CloudDone)
        },
        speech = speech,
    ) {
        Destinations.forEach { (name, icon) ->
            SidebarItem(name == "Library", {}, name, icon = { Icon(icon, null) }, trailing = {
                if (name ==
                    "Updates"
                ) {
                    Badge("12")
                }
            })
            if (name ==
                "Feeds"
            ) {
                SidebarSubItem(false, {}, "Popular this week", icon = { Icon(MaterialSymbols.Rounded.Star, null) })
            }
        }
        SidebarSectionLabel("Pages")
        SidebarSubItem(false, {}, "Downloads", icon = { Icon(MaterialSymbols.Rounded.Download, null) })
        SidebarItem(false, {
        }, "Backups, downloads and storage", icon = { Icon(MaterialSymbols.Rounded.Settings, null) })
    }
}

private const val SAMPLE_COVERS = 40

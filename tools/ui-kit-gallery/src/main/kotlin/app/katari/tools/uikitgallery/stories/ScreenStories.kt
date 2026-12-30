package app.katari.tools.uikitgallery.stories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Folder
import app.katari.icons.materialsymbols.rounded.Public
import app.katari.icons.materialsymbols.rounded.Refresh
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.feedback.EmptyScreen
import app.katari.presentation.kit.feedback.EmptyScreenAction
import app.katari.presentation.kit.feedback.GuidePageHeading
import app.katari.presentation.kit.feedback.GuideScreen
import app.katari.presentation.kit.feedback.InfoScreen
import app.katari.presentation.kit.feedback.LoadingScreen
import app.katari.presentation.kit.feedback.LoadingSubject
import app.katari.presentation.kit.feedback.PageArt
import app.katari.presentation.kit.feedback.ProblemAction
import app.katari.presentation.kit.feedback.ProblemScreen
import app.katari.presentation.kit.layout.CardFlow
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.layout.ScreenFrame
import app.katari.presentation.kit.layout.TwoPanes
import app.katari.presentation.kit.list.DayDate
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.RowGroupHeader
import app.katari.presentation.kit.list.RowGroupItem
import app.katari.presentation.kit.list.RowGroupNote
import app.katari.presentation.kit.list.RowGroupPosition
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.list.ToggleRow
import app.katari.presentation.kit.mascot.PonPose
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.navigation.ScreenAction
import app.katari.presentation.kit.refresh.PullRefresh
import app.katari.presentation.kit.surface.Card
import app.katari.presentation.kit.surface.GroupCard
import app.katari.presentation.kit.surface.LeadArtwork
import app.katari.presentation.kit.surface.LeadArtworkPlace
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.presentation.kit.window.currentWindowLayout
import app.katari.tools.uikitgallery.story.window
import tachiyomi.i18n.*

internal val ScreenStories = listOf(
    window("settings-screen", "A settings screen", "Scaffold", "RowList") {
        Scaffold(
            topBar = { AppBar("Data and storage", navigateUp = {}) },
            actions = listOf(ScreenAction("Back up", {}, ButtonStyle.Tonal), ScreenAction("Restore", {})),
        ) { padding ->
            RowList(contentPadding = padding) {
                repeat(3) { group ->
                    item { RowGroupHeader("Group ${group + 1}") }
                    items(3) { index ->
                        RowGroupItem(RowGroupPosition.of(index, 3)) {
                            ToggleRow("Setting ${index + 1}", index == 1, {}, subtitle = "What it changes, in a line")
                        }
                    }
                }
                item { RowGroupNote("Applies to this device only.") }
            }
        }
    },
    window("dated-rows", "Rows beside their dates", "RowList") {
        Scaffold(topBar = { AppBar("History") }) { padding ->
            RowList(contentPadding = padding) {
                SampleDays.forEachIndexed { index, (date, rows) ->
                    rowsOfDay(
                        key = "day-$index",
                        rows = List(rows) { it },
                        rowKey = { "row-$index-$it" },
                        date = { date },
                        onClickDate = {}.takeIf { date.total != null },
                    ) { row ->
                        SettingsRow(
                            if (row ==
                                0
                            ) {
                                "The Life and Strange Surprizing Adventures of Robinson Crusoe"
                            } else {
                                "Title ${row + 1}"
                            },
                            subtitle = "8:12 PM · Ch. ${row + 1}",
                        )
                    }
                }
            }
        }
    },
    window("empty-screen", "EmptyScreen", "EmptyScreen") {
        Scaffold(topBar = { AppBar("Library") }) { padding ->
            EmptyScreen(
                "Your library is empty",
                Modifier.padding(padding),
                actions = listOf(EmptyScreenAction(MR.strings.action_refresh, MaterialSymbols.Rounded.Refresh) {}),
            )
        }
    },
    window("loading-screen", "LoadingScreen", "LoadingScreen") {
        LoadingScreen(
            message = "Asking the source for its chapters",
            progress = { 0.4f },
            action = { Button("Stop waiting", {}, style = ButtonStyle.Text) },
        )
    },
    window("loading-subject", "LoadingScreen of what is being opened", "LoadingSubject") {
        LoadingScreen(
            message = "Asking the source",
            subject = { LoadingSubject("A Silent Voice", "2 h 10 min") { SampleCover(1, it) } },
        )
    },
    window("loading-subject-plain", "LoadingScreen of something without a picture", "LoadingSubject") {
        LoadingScreen(
            message = "Downloading · 92 MB of 148 MB",
            progress = { 0.62f },
            subject = { LoadingSubject("Episode 7", caption = null) },
            action = { Button("Cancel", {}, style = ButtonStyle.Text) },
        )
    },
    window("problem-screen", "ProblemScreen", "ProblemScreen", "ProblemContent") {
        ProblemScreen(
            "Couldn't open the chapter",
            "HTTP 503: the server is busy. Trying again in a few minutes usually helps.",
            {},
            listOf(
                ProblemAction("Retry", {}, MaterialSymbols.Rounded.Refresh),
                ProblemAction("Open web view", {}, MaterialSymbols.Rounded.Public),
            ),
            title = "Frieren",
            subtitle = "Chapter 128",
            attribution = "Evening Star",
        )
    },
    window("info-screen", "InfoScreen", "InfoScreen") {
        InfoScreen(
            PageArt.Mascot(PonPose.Error),
            "Katari stopped",
            "Something went wrong and the app had to close.",
            "Restart",
            {},
            rejectText = "Share the report",
            onRejectClick = {},
        ) {
            Card(Modifier.padding(horizontal = KatariTheme.spacing.contentInset)) {
                Text(
                    "java.lang.IllegalStateException: closed",
                    Modifier.padding(KatariTheme.spacing.m),
                    role = TextRole.Code,
                )
            }
        }
    },
    window("guide-screen", "GuideScreen", "GuideScreen") {
        GuideScreen(
            1,
            6,
            {
                GuidePageHeading(
                    MaterialSymbols.Rounded.Folder,
                    "Where files go",
                    "Downloads and backups are kept in one folder.",
                )
            },
            "Next",
            {},
            skipText = "Skip",
            onSkipClick = {},
        ) {
            RowGroup {
                row {
                    SettingsRow(
                        "Folder",
                        subtitle = "Not chosen yet",
                        icon = MaterialSymbols.Rounded.Folder,
                        onClick = {},
                    )
                }
            }
        }
    },
    window("guide-screen-heading-only", "GuideScreen without a subtitle", "GuideScreen") {
        GuideScreen(1, 6, { GuidePageHeading(MaterialSymbols.Rounded.Folder, "Storage") }, "Next", {}) {
            RowGroup {
                row { SettingsRow("Folder", icon = MaterialSymbols.Rounded.Folder, onClick = {}) }
            }
        }
    },
    window("two-panes", "List and detail", "TwoPanes") {
        Scaffold(frame = ScreenFrame.ListDetail, topBar = { AppBar("Settings") }) { padding ->
            val list = @Composable {
                RowList(contentPadding = padding) {
                    item {
                        RowGroup {
                            repeat(6) { index ->
                                row { SettingsRow("Section ${index + 1}", opensPage = true, onClick = {}) }
                            }
                        }
                    }
                }
            }
            if (currentWindowLayout().usesTwoPanes) {
                TwoPanes(
                    start = { list() },
                    end = {
                        RowList(contentPadding = padding) {
                            item {
                                RowGroup {
                                    repeat(4) { index -> row { ToggleRow("Setting ${index + 1}", index == 0, {}) } }
                                }
                            }
                        }
                    },
                )
            } else {
                list()
            }
        }
    },
    window("card-flow", "Cards in columns", "CardFlow") {
        Scaffold(topBar = { AppBar("Statistics") }) { padding ->
            CardFlow(firstItemKey = null, contentPadding = padding) {
                items(5) { index ->
                    Column {
                        RowGroupHeader("Card ${index + 1}")
                        RowGroup {
                            repeat(index % 3 + 1) {
                                row { SettingsRow("Row ${it + 1}", subtitle = "Cards of different heights") }
                            }
                        }
                    }
                }
            }
        }
    },
    window("pull-refresh", "PullRefresh while it runs", "PullRefresh") {
        Scaffold(topBar = { AppBar("Updates") }) { padding ->
            PullRefresh(refreshing = true, enabled = true, onRefresh = {}, indicatorPadding = padding) {
                RowList(contentPadding = padding) {
                    item { RowGroup { repeat(8) { index -> row { SettingsRow("Row ${index + 1}") } } } }
                }
            }
        }
    },
    window("lead-artwork", "LeadArtwork, under the app bar and as a card", "LeadArtwork") {
        Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.l)) {
            LeadArtwork(
                LeadArtworkPlace.UnderAppBar(KatariTheme.sizes.touchTarget, PaddingValues()),
                {},
                progress = 0.4f,
            ) { SampleArt(1, it) }
            Column(Modifier.padding(horizontal = KatariTheme.spacing.l)) {
                LeadArtwork(LeadArtworkPlace.Card, {}, progress = 0.4f) { SampleArt(3, it) }
            }
        }
    },
)

private val SampleDays = listOf(
    DayDate("28", "Today", year = null, total = "1h 3m", isToday = true, spoken = "Today, 1h 3m") to 3,
    DayDate("27", "Sun", year = null, total = null, isToday = false, spoken = "Yesterday") to 1,
    DayDate("24", "Thu", year = null, total = "11h 41m", isToday = false, spoken = "4 days ago, 11h 41m") to 1,
    DayDate("30", "Nov", year = null, total = "48m", isToday = false, spoken = "11/30/26, 48m") to 2,
    DayDate("1", "Jan", year = "2025", total = "2h", isToday = false, spoken = "1/1/25, 2h") to 1,
)

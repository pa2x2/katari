package app.katari.tools.uikitgallery.stories

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.content.CalendarDayCell
import app.katari.presentation.kit.content.CoverLettering
import app.katari.presentation.kit.content.FactLines
import app.katari.presentation.kit.content.Figure
import app.katari.presentation.kit.content.FigureGrid
import app.katari.presentation.kit.content.LeadFigure
import app.katari.presentation.kit.content.LegendSwatch
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.content.chartBar
import app.katari.presentation.kit.content.chartCell
import app.katari.presentation.kit.content.chartLegendSample
import app.katari.presentation.kit.content.rememberTitleCover
import app.katari.presentation.kit.layout.DashboardTiles
import app.katari.presentation.kit.layout.TileGrid
import app.katari.presentation.kit.menu.DropdownMenuItem
import app.katari.presentation.kit.surface.DashboardCard
import app.katari.presentation.kit.surface.DashboardCardFooter
import app.katari.presentation.kit.surface.DashboardGoalStrip
import app.katari.presentation.kit.surface.DashboardTile
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.tools.uikitgallery.story.SideBySide
import app.katari.tools.uikitgallery.story.Specimen
import app.katari.tools.uikitgallery.story.specimens

internal val DashboardStories = listOf(
    specimens(
        "dashboard",
        "Dashboard sections",
        "DashboardCard", "DashboardCardFooter", "DashboardTile", "LeadFigure", "DashboardGoalStrip", "DashboardTiles",
        "TileGrid", "FigureGrid", "FactLines",
    ) {
        Specimen("DashboardGoalStrip: under way, reached") {
            Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s)) {
                DashboardGoalStrip(
                    0.6f,
                    "36 of 60 min today",
                    "24 min to go",
                    figure = "12",
                    figureLabel = "day streak",
                )
                DashboardGoalStrip(1f, "Goal reached", "72 min today", figure = "13", figureLabel = "day streak")
            }
        }
        Specimen("DashboardCard with a lead figure, a grid and a footer") {
            DashboardCard(
                title = "This week",
                note = "Mon – Sun",
                actionLabel = "Details",
                onAction = {},
                footer = { DashboardCardFooter({}) { Text("Most active on Sunday", role = TextRole.Supporting) } },
            ) {
                LeadFigure("8 h 42 min", facts = listOf(Figure("14", "sessions"), Figure("37 min", "average"))) {
                    Text("1 h 10 min more than last week", role = TextRole.Supporting, tone = ContentTone.Success)
                }
                FigureGrid(
                    listOf(
                        Figure("128", "chapters"),
                        Figure("6", "episodes"),
                        Figure("3", "titles finished"),
                        Figure("21:00", "usual hour"),
                    ),
                )
            }
        }
        Specimen("DashboardTiles, three and four") {
            DashboardTiles(List(3) { sampleTile(it) })
            DashboardTiles(List(4) { sampleTile(it) })
        }
        Specimen("TileGrid") { TileGrid(List(5) { sampleTile(it) }) }
        Specimen("FactLines") {
            FactLines(
                listOf(
                    Figure("3 March 2024", "Added"),
                    Figure("Yesterday, 21:40", "Last read"),
                    Figure("Evening Star, Dawn Scans and Kobold Kitchen Translations", "Groups"),
                ),
            )
        }
        Specimen("FactLines, each opening a menu") {
            FactLines(listOf(Figure("Kanehito Yamada", "Author"), Figure("Weekly Shonen Sunday", "Magazine"))) {
                DropdownMenuItem("Search", {})
            }
        }
    },
    specimens(
        "charts",
        "Charts and calendars",
        "Modifier.chartBar",
        "Modifier.chartCell",
        "Modifier.chartLegendSample",
        "LegendSwatch",
        "CalendarDayCell",
    ) {
        Specimen("LegendSwatch, in the chart's accents") {
            SideBySide {
                KatariTheme.chart.accents.forEachIndexed { index, color ->
                    LegendSwatch(color)
                    Text("Series ${index + 1}", role = TextRole.Caption)
                }
            }
        }
        Specimen("chartBar, chartCell, chartLegendSample") {
            val accents = KatariTheme.chart.accents
            Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s)) {
                Box(Modifier.fillMaxWidth().height(KatariTheme.spacing.s).chartBar().background(accents[0]))
                Row(horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs)) {
                    accents.forEach { Box(Modifier.size(KatariTheme.sizes.iconSmall).chartCell().background(it)) }
                    Box(Modifier.size(KatariTheme.sizes.iconSmall).chartLegendSample())
                }
            }
        }
        Specimen("CalendarDayCell: past, today, coming; one title, two, three and more; today with covers") {
            Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs)) {
                CalendarWeek(listOf(20 to 0, 21 to 0, 22 to 0, 23 to 0, 24 to 0, 25 to 0, 26 to 0), today = 22)
                CalendarWeek(listOf(1 to 0, 2 to 1, 3 to 0, 4 to 2, 5 to 3, 6 to 4, 7 to 130), today = 1)
                CalendarWeek(listOf(15 to 1, 16 to 7, 17 to 0, 18 to 1, 19 to 0, 20 to 0, 21 to 0), today = 15)
                CalendarWeek(listOf(22 to 0, 23 to 2, 24 to 12, 25 to 0, 26 to 0, 27 to 0, 28 to 0), today = 24)
            }
        }
    },
)

private fun sampleTile(index: Int): @Composable (Modifier) -> Unit = { modifier ->
    DashboardTile(modifier, onClick = {}) {
        Text("${(index + 3) * 7}", role = TextRole.Metric)
        Text(
            listOf("day streak", "chapters", "hours watched", "titles")[index % 4],
            role = TextRole.Supporting,
            wholeWords = true,
        )
    }
}

/** A week of days with how many titles each has. */
@Composable
private fun CalendarWeek(days: List<Pair<Int, Int>>, today: Int) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        days.forEach { (day, count) ->
            val titles = List(count) { WeekTitles[(day + it) % WeekTitles.size] }
            CalendarDayCell(
                day = "$day",
                today = day == today,
                past = day < today,
                onClick = {},
                modifier = Modifier.weight(1f),
                titles = titles,
            ) { index ->
                Image(rememberTitleCover(titles[index], CoverLettering.Initial), contentDescription = null)
            }
        }
    }
}

private val WeekTitles = listOf("Twenty Years After", "吾輩は猫である", "Mobile Suit", "If", "Frankenstein")

package app.katari.tools.uikitgallery.stories

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.content.CalendarDayCell
import app.katari.presentation.kit.content.FactLines
import app.katari.presentation.kit.content.Figure
import app.katari.presentation.kit.content.FigureGrid
import app.katari.presentation.kit.content.LeadFigure
import app.katari.presentation.kit.content.LegendSwatch
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.content.chartBar
import app.katari.presentation.kit.content.chartCell
import app.katari.presentation.kit.content.chartLegendSample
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
        "EventDots",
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
        Specimen("CalendarDayCell: past, today, coming, with events") {
            Row {
                CalendarDayCell("20", false, true, 0, {}, Modifier.weight(1f))
                CalendarDayCell("21", false, true, 2, {}, Modifier.weight(1f))
                CalendarDayCell("22", true, false, 1, {}, Modifier.weight(1f))
                CalendarDayCell("23", false, false, 3, {}, Modifier.weight(1f))
                CalendarDayCell("24", false, false, 9, {}, Modifier.weight(1f))
                CalendarDayCell("25", false, false, 0, {}, Modifier.weight(1f))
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

package app.katari.tools.uikitgallery.stories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontFamily
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Add
import app.katari.icons.materialsymbols.rounded.Archive
import app.katari.icons.materialsymbols.rounded.Block
import app.katari.icons.materialsymbols.rounded.Book
import app.katari.icons.materialsymbols.rounded.Brightness6
import app.katari.icons.materialsymbols.rounded.Check
import app.katari.icons.materialsymbols.rounded.Download
import app.katari.icons.materialsymbols.rounded.Error
import app.katari.icons.materialsymbols.rounded.Keyboard
import app.katari.icons.materialsymbols.rounded.LocalLibrary
import app.katari.icons.materialsymbols.rounded.MoreVert
import app.katari.icons.materialsymbols.rounded.Settings
import app.katari.icons.materialsymbols.rounded.Star
import app.katari.icons.materialsymbols.rounded.Storage
import app.katari.icons.materialsymbols.rounded.Sync
import app.katari.icons.materialsymbols.roundedfilled.CheckCircle
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.content.TonedSpan
import app.katari.presentation.kit.content.skeleton
import app.katari.presentation.kit.control.SegmentedButtons
import app.katari.presentation.kit.control.StepperKind
import app.katari.presentation.kit.list.CheckRow
import app.katari.presentation.kit.list.ChoiceRow
import app.katari.presentation.kit.list.CollapsibleRowGroupHeader
import app.katari.presentation.kit.list.CollapsibleRowGroupSubheader
import app.katari.presentation.kit.list.ColorChoiceRow
import app.katari.presentation.kit.list.ControlRow
import app.katari.presentation.kit.list.FontChoiceRow
import app.katari.presentation.kit.list.InfoRow
import app.katari.presentation.kit.list.MarkerLine
import app.katari.presentation.kit.list.NumberChoiceRow
import app.katari.presentation.kit.list.PlainRows
import app.katari.presentation.kit.list.PositionChoiceRow
import app.katari.presentation.kit.list.ProvideRowDensity
import app.katari.presentation.kit.list.ReorderHandle
import app.katari.presentation.kit.list.RowAction
import app.katari.presentation.kit.list.RowActions
import app.katari.presentation.kit.list.RowDensity
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.RowGroupAction
import app.katari.presentation.kit.list.RowGroupGap
import app.katari.presentation.kit.list.RowGroupHeader
import app.katari.presentation.kit.list.RowGroupItem
import app.katari.presentation.kit.list.RowGroupNote
import app.katari.presentation.kit.list.RowGroupPosition
import app.katari.presentation.kit.list.RowGroupSeparator
import app.katari.presentation.kit.list.RowGroupSubheader
import app.katari.presentation.kit.list.RowGroupSummaryHeader
import app.katari.presentation.kit.list.SearchResultRow
import app.katari.presentation.kit.list.SelectRow
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.list.SliderRow
import app.katari.presentation.kit.list.SortRow
import app.katari.presentation.kit.list.StepperRow
import app.katari.presentation.kit.list.SwipeAction
import app.katari.presentation.kit.list.SwipeActionsRow
import app.katari.presentation.kit.list.TallyRow
import app.katari.presentation.kit.list.ThemeChoiceRow
import app.katari.presentation.kit.list.ToggleRow
import app.katari.presentation.kit.list.TriStateRow
import app.katari.presentation.kit.list.treeBranch
import app.katari.presentation.kit.list.treeStem
import app.katari.presentation.kit.surface.Avatar
import app.katari.presentation.kit.surface.AvatarSize
import app.katari.presentation.kit.surface.GroupCard
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.tools.uikitgallery.story.Specimen
import app.katari.tools.uikitgallery.story.specimens
import eu.kanade.domain.ui.model.AppTheme
import tachiyomi.core.common.preference.TriState

private const val LONG_TITLE = "Automatically download new chapters of the series in these categories"
private const val LONG_CHOICE = "Gemma 3n E4B instruction-tuned, eight-bit, from the community on Hugging Face"
private const val LONG_SUBTITLE =
    "Only over an unmetered connection, and only while the device is charging and has room for them"

internal val RowStories = listOf(
    specimens("settings-rows", "Settings rows", "SettingsRow", "ToggleRow", "InfoRow", "RowActions") {
        Specimen("SettingsRow: title, subtitle, icon, page, state, alert, long, off", bleeds = true) {
            RowGroup {
                row { SettingsRow("Clear cache", onClick = {}) }
                row { SettingsRow("Clear cache", subtitle = "212 MB used", onClick = {}) }
                row {
                    SettingsRow(
                        "Library",
                        subtitle = "Categories, updates",
                        icon = MaterialSymbols.Rounded.LocalLibrary,
                        opensPage = true,
                        onClick = {},
                    )
                }
                row {
                    SettingsRow(
                        "Sync",
                        icon = MaterialSymbols.Rounded.Sync,
                        subtitle = "Last synced 5 minutes ago",
                        subtitleState = TonedSpan("Live", ContentTone.Success),
                        opensPage = true,
                        onClick = {},
                    )
                }
                row {
                    SettingsRow(
                        "Backups",
                        icon = MaterialSymbols.Rounded.Archive,
                        iconAlert = true,
                        subtitle = "The last backup failed",
                        subtitleTone = ContentTone.Error,
                        opensPage = true,
                        onClick = {},
                    )
                }
                row {
                    SettingsRow(
                        LONG_TITLE,
                        subtitle = LONG_SUBTITLE,
                        icon = MaterialSymbols.Rounded.Download,
                        onClick = {},
                    )
                }
                row {
                    SettingsRow(
                        "Not available here",
                        subtitle = "Needs a newer version",
                        icon = MaterialSymbols.Rounded.Block,
                        enabled = false,
                        onClick = {},
                    )
                }
                row { SettingsRow("Expanded", subtitle = "Holds rows under it", expanded = true, onClick = {}) }
                row { SettingsRow("A nested row", nested = true, onClick = {}) }
            }
        }
        Specimen("ToggleRow: off, on, with a page, a page and a button, long, disabled", bleeds = true) {
            RowGroup {
                row { ToggleRow("Keep screen on", false, {}) }
                row {
                    ToggleRow("Keep screen on", true, {
                    }, subtitle = "While reading", icon = MaterialSymbols.Rounded.Brightness6)
                }
                row { ToggleRow("History", true, {}, subtitle = "Opens its own page", onOpen = {}) }
                row {
                    ToggleRow(
                        "MangaDex",
                        true,
                        {},
                        subtitle = "English",
                        onOpen = {},
                        preview = { IconButton(MaterialSymbols.Rounded.Settings, "Settings", {}) },
                    )
                }
                row { ToggleRow(LONG_TITLE, true, {}, subtitle = LONG_SUBTITLE) }
                row { ToggleRow("Disabled, on", true, {}, enabled = false) }
                row { ToggleRow("Disabled, off", false, {}, enabled = false) }
            }
        }
        Specimen("The same rows in a sheet", bleeds = true) {
            ProvideRowDensity(RowDensity.Compact) {
                RowGroup {
                    row { SettingsRow("Clear cache", subtitle = "212 MB used", onClick = {}) }
                    row { ToggleRow("Keep screen on", true, {}, subtitle = "While reading") }
                    row { ToggleRow("Crop borders", false, {}) }
                }
            }
        }
        Specimen("RowActions under a row, InfoRow", bleeds = true) {
            RowGroup {
                row {
                    Column {
                        SettingsRow("Theme", subtitle = "Nord here, Tako on your tablet")
                        RowActions(listOf(RowAction("Keep here", {}), RowAction("Use the tablet's", {})))
                    }
                }
                row { InfoRow("Settings apply to every profile on this device.") }
            }
        }
    },
    specimens(
        "choice-rows",
        "Choice rows",
        "CheckRow",
        "ChoiceRow",
        "TriStateRow",
        "SortRow",
        "SelectRow",
        "ProvideRowDensity",
    ) {
        RowDensity.entries.forEach { density ->
            Specimen("$density", bleeds = true) {
                ProvideRowDensity(density) {
                    RowGroup {
                        row { CheckRow("Reading", true, {}) }
                        row { CheckRow("Plan to read", false, {}, subtitle = "24 titles") }
                        row {
                            CheckRow(
                                "Settings",
                                true,
                                {},
                                subtitle = "Replaces this device's settings",
                                subtitleTone = ContentTone.Warning,
                            )
                        }
                        row { CheckRow("Mina", true, {}, avatar = { Avatar(3, AvatarSize.Row) }) }
                        row { ChoiceRow("By title", true, {}) }
                        row { ChoiceRow("By last read", false, {}, subtitle = "Newest first") }
                        row { ChoiceRow("Off", false, {}, enabled = false) }
                        TriState.entries.forEach { state -> row { TriStateRow("Downloaded", state, {}) } }
                        row { TriStateRow("Portuguese (Brazil)", TriState.ENABLED_IS, {}, subtitle = "128 chapters") }
                        row { SortRow("Alphabetical", false, {}) }
                        row { SortRow("Unread count", null, {}) }
                        row { SelectRow("Language", listOf("English", "Japanese"), 0, {}) }
                        row { SelectRow("Language", listOf("English", "Japanese"), 0, {}, enabled = false) }
                        row { SelectRow("Model", listOf(LONG_CHOICE, "Small"), 0, {}) }
                    }
                }
            }
        }
    },
    specimens(
        "value-rows",
        "Value rows",
        "SliderRow", "StepperRow", "ControlRow", "ColorChoiceRow", "ColorSwatches", "PositionChoiceRow",
        "NumberChoiceRow", "FontChoiceRow", "ThemeChoiceRow",
    ) {
        Specimen("SliderRow, StepperRow, ControlRow", bleeds = true) {
            RowGroup {
                row { SliderRow("Brightness", 40, 0..100, {}, valueText = "40%", steps = 0) }
                row { SliderRow("Page gap", 2, 0..5, {}, subtitle = LONG_SUBTITLE) }
                row { SliderRow("Off", 2, 0..5, {}, enabled = false) }
                row {
                    StepperRow("Text size", 110, 50..200, 10, StepperKind.TextSize, {
                        "$it%"
                    }, "%", "Less", "More", "Edit", {})
                }
                row {
                    StepperRow(
                        "Speed", 100, 25..400, 25, StepperKind.Amount, { "$it%" }, "%", "Less", "More", "Edit", {},
                        subtitle = LONG_SUBTITLE,
                    )
                }
                row {
                    ControlRow(title = "Theme", supportingText = "Follows the system") {
                        SegmentedButtons(listOf("System", "Light", "Dark"), "System", {}, { it })
                    }
                }
            }
        }
        Specimen("Colours, positions, numbers, fonts", bleeds = true) {
            val colors = KatariTheme.chart.accents.map { it.toArgb() }
            RowGroup {
                row { ColorChoiceRow("Text colour", colors, colors[1], {}) }
                row { PositionChoiceRow("Position", List(9) { "Place $it" }, 7, {}, actionLabel = "Reset") }
                row { NumberChoiceRow("Episode", (1..24).toList(), 5, {}, "Go to", supportingText = "Season 1") }
                row { NumberChoiceRow("Episode", (1..140).toList(), 65, {}, "Go to") }
                row { FontChoiceRow("Serif", FontFamily.Serif, true, {}) }
                row { FontChoiceRow("Monospace", FontFamily.Monospace, false, {}) }
            }
        }
        Specimen("ThemeChoiceRow", bleeds = true) {
            RowGroup {
                row { ThemeChoiceRow(AppTheme.entries.filter { it.titleRes != null }, AppTheme.DEFAULT, false, {}) }
            }
        }
    },
    specimens(
        "row-groups",
        "Row groups and their headers",
        "RowGroupItem", "RowGroupHeader", "RowGroupGap", "RowGroup", "RowGroupSummaryHeader", "RowGroupSubheader",
        "RowGroupSeparator", "RowGroupNote", "RowGroupAction", "CollapsibleRowGroupHeader",
        "CollapsibleRowGroupSubheader", "PlainRows",
    ) {
        Specimen("Header with an icon, trailing and actions; a subheader and separator inside", bleeds = true) {
            RowGroupHeader("General")
            RowGroup {
                row { SettingsRow("Language", subtitle = "English", onClick = {}) }
                row { RowGroupSubheader("Dates") }
                row { SettingsRow("Date format", subtitle = "22/12/2026", onClick = {}) }
                row { SettingsRow("Relative dates", subtitle = "Today instead of a date", onClick = {}) }
            }
            RowGroupGap()
            GroupCard(Modifier.padding(horizontal = KatariTheme.spacing.m)) {
                Column {
                    SettingsRow("Above a RowGroupSeparator")
                    RowGroupSeparator()
                    SettingsRow("Below it")
                }
            }
            RowGroupHeader(
                "Storage",
                icon = MaterialSymbols.Rounded.Storage,
                actions = { IconButton(MaterialSymbols.Rounded.Add, "Add", {}) },
            )
            RowGroup { row { SettingsRow("Folder", subtitle = "/storage/emulated/0/Katari", onClick = {}) } }
            RowGroupNote("Downloads and backups go in this folder.")
            RowGroupNote("The folder can't be reached.", showIcon = true, tone = ContentTone.Error)
            RowGroupAction("Type the code instead", {}, icon = MaterialSymbols.Rounded.Keyboard)
        }
        Specimen("Summary header", bleeds = true) {
            RowGroupSummaryHeader("Monday, 21 December", "2 h 14 min", onClick = {}, onClickLabel = "Sessions")
            RowGroup { row { SettingsRow("Frieren", subtitle = "3 episodes") } }
        }
        Specimen("Collapsible headers, closed, open, failed, long", bleeds = true) {
            CollapsibleRowGroupHeader("Volume 3", "9 chapters", false, {})
            CollapsibleRowGroupHeader("Volume 2", "9 chapters", true, {}, icon = MaterialSymbols.Rounded.Book)
            RowGroup {
                row { SettingsRow("Chapter 9") }
                row { CollapsibleRowGroupSubheader("Extras", "2", false, {}) }
                row { CollapsibleRowGroupSubheader("Omake", "4", true, {}, icon = MaterialSymbols.Rounded.Star) }
            }
            CollapsibleRowGroupHeader(
                "Failed",
                "2 sources",
                true,
                {},
                error = true,
                icon = MaterialSymbols.Rounded.Error,
            )
            CollapsibleRowGroupHeader(LONG_TITLE, "128 chapters · 3 failed", false, {}, actions = {
                IconButton(MaterialSymbols.Rounded.MoreVert, "More", {})
            })
        }
        Specimen("Selected rows", bleeds = true) {
            Column {
                RowGroupPosition.entries.filter { it != RowGroupPosition.Alone }.forEach { position ->
                    RowGroupItem(position, selected = position == RowGroupPosition.Middle, inSelectedCard = true) {
                        SettingsRow("Row, $position", onClick = {})
                    }
                }
            }
        }
        Specimen("PlainRows", bleeds = true) {
            PlainRows {
                Column {
                    ToggleRow("Outline", true, {})
                    SliderRow("Size", 3, 0..5, {})
                }
            }
        }
    },
    specimens(
        "list-pieces",
        "Rows for particular lists",
        "TallyRow", "SearchResultRow", "SwipeActionsRow", "ReorderHandle", "MarkerLine",
        "Modifier.skeleton", "Modifier.treeStem", "Modifier.treeBranch",
    ) {
        Specimen("TallyRow", bleeds = true) {
            RowGroup {
                row { TallyRow("21:04 – 22:10", "1 h 6 min", heading = true) }
                row { TallyRow("Episode 4", "24 min", mark = MaterialSymbols.RoundedFilled.CheckCircle) }
                row { TallyRow("Episode 5 with a name long enough to wrap past one line of a phone", "12 min") }
            }
        }
        Specimen("SearchResultRow", bleeds = true) {
            RowGroup {
                row { SearchResultRow("…and the white rabbit ran close by her, looking at its watch…", 13, 19, {}) }
            }
        }
        Specimen("ReorderHandle in a row, SwipeActionsRow at rest", bleeds = true) {
            RowGroup {
                row { SettingsRow("Reading", trailing = { ReorderHandle() }) }
                row {
                    SwipeActionsRow(
                        SwipeAction("Read", MaterialSymbols.Rounded.Check, {}),
                        SwipeAction("Download", MaterialSymbols.Rounded.Download, {}),
                    ) { SettingsRow("Swipe me", onClick = {}) }
                }
            }
        }
        Specimen("MarkerLine", bleeds = true) {
            Column(
                Modifier.padding(horizontal = KatariTheme.spacing.contentInset),
                Arrangement.spacedBy(KatariTheme.spacing.m),
            ) {
                MarkerLine("Missing 3 chapters")
                MarkerLine("Missing 3 chapters", tone = ContentTone.Warning)
                MarkerLine(null)
            }
        }
        Specimen("treeStem and treeBranch, under an opened title", bleeds = true) {
            val stem = KatariTheme.spacing.xxl
            Column {
                SettingsRow(
                    "Frieren",
                    subtitle = "2 merged",
                    modifier = Modifier.treeStem(stem, KatariTheme.spacing.xl),
                )
                listOf("MangaDex", "Webtoons").forEachIndexed { index, source ->
                    Box(Modifier.fillMaxWidth().treeBranch(stem, last = index == 1).padding(start = stem)) {
                        SettingsRow(source)
                    }
                }
            }
        }
        Specimen("Skeleton") { Box(Modifier.fillMaxWidth().height(KatariTheme.sizes.artworkLarge).skeleton()) }
    },
)

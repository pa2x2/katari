package app.katari.tools.uikitgallery.stories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.state.ToggleableState
import app.katari.icons.custommaterialsymbols.CustomMaterialSymbols
import app.katari.icons.custommaterialsymbols.rounded.ReaderRightToLeft
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.ViewList
import app.katari.icons.materialsymbols.rounded.ArrowDownward
import app.katari.icons.materialsymbols.rounded.ArrowUpward
import app.katari.icons.materialsymbols.roundedfilled.ViewModule
import app.katari.presentation.kit.content.PageBackground
import app.katari.presentation.kit.content.PageBackgroundPicture
import app.katari.presentation.kit.content.ReadingPalettePicture
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.control.Checkbox
import app.katari.presentation.kit.control.ChoiceIconPicture
import app.katari.presentation.kit.control.ChoicePage
import app.katari.presentation.kit.control.ChoiceTile
import app.katari.presentation.kit.control.ConnectedToggleGroup
import app.katari.presentation.kit.control.ConnectedToggleRow
import app.katari.presentation.kit.control.MultiSegmentedButtons
import app.katari.presentation.kit.control.PictureChoiceTile
import app.katari.presentation.kit.control.RadioButton
import app.katari.presentation.kit.control.SegmentedButtons
import app.katari.presentation.kit.control.SegmentedIconButtons
import app.katari.presentation.kit.control.SelectionMark
import app.katari.presentation.kit.control.Slider
import app.katari.presentation.kit.control.Stepper
import app.katari.presentation.kit.control.StepperKind
import app.katari.presentation.kit.control.Switch
import app.katari.presentation.kit.control.TriStateCheckbox
import app.katari.presentation.kit.control.VerticalSlider
import app.katari.presentation.kit.gesture.TapZone
import app.katari.presentation.kit.gesture.TapZoneLegend
import app.katari.presentation.kit.gesture.TapZonePicture
import app.katari.presentation.kit.gesture.TapZoneRole
import app.katari.presentation.kit.list.ChoiceTileGrid
import app.katari.presentation.kit.surface.Surface
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.ReadingPalette
import app.katari.presentation.kit.theme.TextRole
import app.katari.tools.uikitgallery.story.SideBySide
import app.katari.tools.uikitgallery.story.Specimen
import app.katari.tools.uikitgallery.story.specimens

private val Directions = listOf("Left to right", "Right to left", "Vertical")

internal val ControlStories = listOf(
    specimens("toggles", "Toggles", "Switch", "Checkbox", "TriStateCheckbox", "RadioButton", "SelectionMark") {
        listOf(true, false).forEach { enabled ->
            Specimen(if (enabled) "Enabled" else "Disabled") {
                SideBySide {
                    listOf(false, true).forEach { on ->
                        Switch(on, {}, enabled = enabled)
                        Checkbox(on, {}, enabled = enabled)
                        RadioButton(on, {}, enabled = enabled)
                    }
                    TriStateCheckbox(ToggleableState.Indeterminate, {}, enabled = enabled)
                }
            }
        }
        Specimen("SelectionMark, on a surface and over media") {
            SideBySide {
                listOf(false, true).forEach { SelectionMark(it) }
                Surface(container = SurfaceContainer.Media) {
                    Row(Modifier.padding(KatariTheme.spacing.s)) {
                        listOf(false, true).forEach { SelectionMark(it, onMedia = true) }
                    }
                }
            }
        }
    },
    specimens(
        "segments",
        "Segments and connected toggles",
        "SegmentedButtons",
        "SegmentedIconButtons",
        "MultiSegmentedButtons",
        "ConnectedToggleRow",
        "ConnectedToggleGroup",
    ) {
        Specimen("SegmentedButtons, two to four options") {
            Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s)) {
                SegmentedButtons(listOf("Light", "Dark"), "Dark", {}, { it })
                SegmentedButtons(listOf("System", "Light", "Dark"), "System", {}, { it })
                SegmentedButtons(listOf("Off", "Low", "Medium", "High"), "Medium", {}, { it })
                SegmentedButtons(Directions, Directions[1], {}, { it })
                SegmentedButtons(listOf("System", "Light", "Dark"), "System", {}, { it }, enabled = false)
            }
        }
        Specimen("With icons") {
            SegmentedButtons(
                listOf("List", "Grid"),
                "Grid",
                {},
                { it },
                icon = {
                    if (it ==
                        "List"
                    ) {
                        MaterialSymbols.AutoMirroredRounded.ViewList
                    } else {
                        MaterialSymbols.RoundedFilled.ViewModule
                    }
                },
            )
        }
        Specimen("SegmentedIconButtons") {
            SideBySide {
                listOf(true, false).forEach { enabled ->
                    SegmentedIconButtons(
                        listOf(true, false),
                        true,
                        {},
                        { if (it) MaterialSymbols.Rounded.ArrowUpward else MaterialSymbols.Rounded.ArrowDownward },
                        { if (it) "Ascending" else "Descending" },
                        enabled = enabled,
                    )
                }
            }
        }
        Specimen("MultiSegmentedButtons") {
            MultiSegmentedButtons(listOf("Wi-Fi", "Charging", "Idle"), setOf("Wi-Fi", "Idle"), { _, _ -> }, { it })
        }
        Specimen("ConnectedToggleRow", bleeds = true) {
            ConnectedToggleRow(
                listOf("All", "Manga", "Anime", "Books", "Light novels", "Music"),
                {
                    it
                },
                { it == "Manga" },
                {},
                { it },
            )
        }
        Specimen("ConnectedToggleGroup") {
            ConnectedToggleGroup(listOf("Day", "Week", "Month"), { it == "Week" }, {}, { it })
        }
    },
    specimens("sliders", "Sliders and steppers", "Slider", "VerticalSlider", "Stepper") {
        Specimen("Slider: start, middle, end, stepped, disabled") {
            Slider(0f, {}, "Position", "0%")
            Slider(0.5f, {}, "Position", "50%")
            Slider(1f, {}, "Position", "100%")
            Slider(3, {}, "Columns", "3", valueRange = 1..6)
            Slider(0.5f, {}, "Position", "50%", enabled = false)
        }
        Specimen("Slider over media") {
            Surface(container = SurfaceContainer.Media) { Slider(0.4f, {}, "Position", "40%", onMedia = true) }
        }
        Specimen("VerticalSlider") {
            Box(Modifier.height(KatariTheme.sizes.artworkLarge * 2)) { VerticalSlider(0.4f, {}, "Position", "40%") }
        }
        Specimen("Stepper: an amount, a text size, at its limit") {
            SideBySide {
                SampleStepper(100, StepperKind.Amount)
                SampleStepper(100, StepperKind.TextSize)
                SampleStepper(200, StepperKind.Amount)
            }
        }
    },
    specimens(
        "choice-tiles",
        "Choice tiles",
        "ChoiceTile", "PictureChoiceTile", "ChoicePage", "ChoiceIconPicture", "TapZonePicture",
        "PageBackgroundPicture", "ReadingPalettePicture", "ChoiceTileGrid", "TapZoneLegend",
    ) {
        Specimen("Reading modes, one kept but not applying, one tagged") {
            ChoiceTileGrid(Directions) { direction ->
                PictureChoiceTile(
                    direction,
                    direction == Directions[1],
                    {},
                    tag = "default".takeIf { direction == Directions[0] },
                    applies = direction != Directions[2],
                ) { ChoiceIconPicture(CustomMaterialSymbols.Rounded.ReaderRightToLeft) }
            }
        }
        Specimen("Backgrounds") {
            ChoiceTileGrid(PageBackground.entries) { background ->
                PictureChoiceTile(background.name, background == PageBackground.Gray, {}) {
                    PageBackgroundPicture(background)
                }
            }
        }
        Specimen("Reading colours") {
            val palettes = listOf(
                "Paper" to ReadingPalette.Paper,
                "Dusk" to ReadingPalette.Dusk,
                "Ink" to ReadingPalette.Ink,
            )
            ChoiceTileGrid(palettes) { (name, palette) ->
                PictureChoiceTile(name, name == "Paper", {}) { ReadingPalettePicture(palette) }
            }
        }
        Specimen("Tap zones and their legend") {
            ChoiceTileGrid(TapLayouts) { (name, zones) ->
                PictureChoiceTile(name, name == "Sides", {}) { TapZonePicture(zones) }
            }
            TapZoneLegend(listOf(TapZoneRole.Previous, TapZoneRole.Menu, TapZoneRole.Next))
        }
        Specimen("ChoiceTile, bare, with a ChoicePage") {
            ChoiceTile(selected = false, onClick = {}) {
                ChoicePage { Text("Aa", Modifier.align(Alignment.Center), role = TextRole.SectionTitle) }
            }
        }
    },
)

internal val SampleTapZones = listOf(
    TapZone(0f, 0f, 0.33f, 1f, TapZoneRole.Previous),
    TapZone(0.33f, 0f, 0.66f, 1f, TapZoneRole.Menu),
    TapZone(0.66f, 0f, 1f, 1f, TapZoneRole.Next),
)

private val TapLayouts = listOf(
    "Sides" to SampleTapZones,
    "Rows" to listOf(
        TapZone(0f, 0f, 1f, 0.33f, TapZoneRole.Previous),
        TapZone(0f, 0.33f, 1f, 0.66f, TapZoneRole.Menu),
        TapZone(0f, 0.66f, 1f, 1f, TapZoneRole.Next),
    ),
    "Off" to emptyList(),
)

@Composable
private fun SampleStepper(value: Int, kind: StepperKind) {
    Stepper(value, 50..200, 10, kind, { "$it%" }, "%", "Less", "More", "Edit", {})
}

package app.katari.tools.uikitgallery.stories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.text.input.TextFieldValue
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.Label
import app.katari.presentation.kit.content.RichText
import app.katari.presentation.kit.field.AutocompleteTextField
import app.katari.presentation.kit.field.DatePicker
import app.katari.presentation.kit.field.PasswordField
import app.katari.presentation.kit.field.PickerCell
import app.katari.presentation.kit.field.PickerCellKind
import app.katari.presentation.kit.field.PlainTextField
import app.katari.presentation.kit.field.RichTextField
import app.katari.presentation.kit.field.SearchField
import app.katari.presentation.kit.field.SecureTextField
import app.katari.presentation.kit.field.TextField
import app.katari.presentation.kit.field.TimePicker
import app.katari.presentation.kit.field.rememberDatePickerState
import app.katari.presentation.kit.field.rememberTimePickerState
import app.katari.presentation.kit.surface.GroupCard
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.tools.uikitgallery.story.SideBySide
import app.katari.tools.uikitgallery.story.Specimen
import app.katari.tools.uikitgallery.story.specimens
import com.mohamedrejeb.richeditor.model.rememberRichTextState

internal val FieldStories = listOf(
    specimens("text-fields", "Text fields", "TextField", "SecureTextField", "PasswordField", "AutocompleteTextField") {
        Specimen("Empty with a label, a placeholder, filled") {
            FieldColumn {
                TextField("", {}, Modifier.fillMaxWidth(), label = "Name")
                TextField("", {}, Modifier.fillMaxWidth(), placeholder = "https://")
                TextField("Reading list", {}, Modifier.fillMaxWidth(), label = "Name")
            }
        }
        Specimen("Icon, suffix, supporting text, error, disabled, read only") {
            FieldColumn {
                TextField("shonen", {
                }, Modifier.fillMaxWidth(), label = "Tag", leadingIcon = MaterialSymbols.AutoMirroredRounded.Label)
                TextField("90", {
                }, Modifier.fillMaxWidth(), label = "Goal", suffix = "min", supportingText = "Counts every day")
                TextField(
                    "nas.local",
                    {},
                    Modifier.fillMaxWidth(),
                    label = "Address",
                    supportingText = "The server didn't answer",
                    isError = true,
                )
                TextField("Fixed", {}, Modifier.fillMaxWidth(), label = "Name", enabled = false)
                TextField("Read only", {}, Modifier.fillMaxWidth(), label = "Name", readOnly = true)
            }
        }
        Specimen("PasswordField, SecureTextField") {
            FieldColumn {
                PasswordField(
                    rememberTextFieldState("secret"),
                    "Password",
                    ContentType.Password,
                    Modifier.fillMaxWidth(),
                )
                SecureTextField(
                    rememberTextFieldState("secret"),
                    Modifier.fillMaxWidth(),
                    label = "Password",
                    revealed = true,
                )
            }
        }
        Specimen("AutocompleteTextField") {
            AutocompleteTextField(TextFieldValue("Shin"), {}, false, {}, Modifier.fillMaxWidth(), label = "Author") {}
        }
    },
    specimens(
        "search-fields",
        "Search and writing fields",
        "SearchField",
        "PlainTextField",
        "RichTextField",
        "RichText",
    ) {
        Specimen("SearchField, empty and with a query") {
            FieldColumn {
                SearchField("", {}, "Search languages", Modifier.fillMaxWidth())
                SearchField("Portuguese", {}, "Search languages", Modifier.fillMaxWidth())
            }
        }
        Specimen("SearchField in a card") {
            GroupCard {
                SearchField("", {}, "Search languages", Modifier.fillMaxWidth().padding(KatariTheme.spacing.m))
            }
        }
        Specimen("PlainTextField, empty and written") {
            FieldColumn {
                PlainTextField(rememberTextFieldState(), "Text to translate", Modifier.fillMaxWidth())
                PlainTextField(rememberTextFieldState("The wind rises"), "Text to translate", Modifier.fillMaxWidth())
            }
        }
        Specimen("RichTextField and RichText") {
            val empty = rememberRichTextState()
            val written = rememberRichTextState()
            remember(written) {
                written.setMarkdown("Read **twice**, with [a link](https://katari.app)\n\n- one\n- two")
            }
            FieldColumn {
                RichTextField(empty, "Notes", Modifier.fillMaxWidth())
                RichText(written)
            }
        }
    },
    specimens(
        "pickers",
        "Date and time",
        "DatePicker",
        "PickerCell",
        "rememberDatePickerState",
        "TimePicker",
        "rememberTimePickerState",
    ) {
        Specimen("DatePicker", bleeds = true) {
            DatePicker(rememberDatePickerState(SAMPLE_DAY_MILLIS), title = "Remind on")
        }
        Specimen("TimePicker") { TimePicker(rememberTimePickerState(21, 30, is24Hour = true)) }
        Specimen("PickerCell: plain, picked, off, a period") {
            SideBySide {
                PickerCell("12", false, true, PickerCellKind.Day) {}
                PickerCell("13", true, true, PickerCellKind.Day) {}
                PickerCell("14", false, false, PickerCellKind.Day) {}
                PickerCell("December", true, true, PickerCellKind.Period) {}
            }
        }
    },
)

@Composable
private fun FieldColumn(content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m)) { content() }
}

// 22 December 2026
private const val SAMPLE_DAY_MILLIS = 1_797_897_600_000L

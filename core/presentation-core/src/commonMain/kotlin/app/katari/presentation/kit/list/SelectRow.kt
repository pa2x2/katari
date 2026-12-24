package app.katari.presentation.kit.list

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.field.FieldMenu
import app.katari.presentation.kit.field.fieldTextStyle
import app.katari.presentation.kit.focus.controlPlace
import app.katari.presentation.kit.menu.DropdownMenuItem

/**
 * A labelled field that opens a menu of [options]; [selectedIndex] outside them shows an empty field. A long choice wraps, as it does in the
 * menu. [isError] marks
 * a choice that is not valid, such as a filter combination the source rejects.
 */
@Composable
fun SelectRow(
    label: String,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isError: Boolean = false,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = enabled && !expanded },
        modifier = modifier,
    ) {
        OutlinedTextField(
            modifier = Modifier
                .controlPlace(enabled)
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled)
                .fillMaxWidth()
                .padding(horizontal = LocalRowInset.current, vertical = LocalRowDensity.current.verticalPadding),
            label = { Text(label) },
            value = options.getOrNull(selectedIndex).orEmpty(),
            onValueChange = {},
            enabled = enabled,
            readOnly = true,
            isError = isError,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            textStyle = fieldTextStyle(),
        )
        FieldMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEachIndexed { index, option ->
                DropdownMenuItem(
                    label = option,
                    onClick = {
                        onSelect(index)
                        expanded = false
                    },
                    selected = index == selectedIndex,
                )
            }
        }
    }
}

package eu.kanade.tachiyomi.ui.browse.source.browse.preset

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.ArrowDropDown
import app.katari.icons.materialsymbols.rounded.Bookmark
import app.katari.icons.materialsymbols.rounded.BookmarkAdd
import app.katari.icons.materialsymbols.rounded.Check
import app.katari.icons.materialsymbols.rounded.Delete
import app.katari.icons.materialsymbols.rounded.Edit
import app.katari.icons.materialsymbols.rounded.Save
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.chip.AssistChip
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.menu.DropdownMenu
import app.katari.presentation.kit.menu.DropdownMenuDivider
import app.katari.presentation.kit.menu.DropdownMenuItem
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.i18n.text.setApart
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Names the preset the draft came from, and says when the draft has changed since, and opens the preset menu: apply,
 * edit, or delete a preset, update the changed one, or save the draft as a new one. Saving is offered only while the
 * draft can be saved.
 */
@Composable
internal fun SourceFilterPresetChip(actions: SourceFilterPresetActions, canSave: Boolean) {
    var expanded by remember { mutableStateOf(false) }
    val changedNote = stringResource(MR.strings.filter_preset_changed).takeIf { actions.currentPresetChanged }
    Box {
        AssistChip(
            onClick = { expanded = true },
            icon = MaterialSymbols.Rounded.Bookmark,
            trailingIcon = MaterialSymbols.Rounded.ArrowDropDown,
            enabled = actions.hasMenu,
            onClickLabel = stringResource(MR.strings.browse_filter_presets),
        ) {
            Row {
                Text(
                    text = actions.currentPresetName ?: stringResource(MR.strings.filter_no_preset),
                    modifier = Modifier.weight(1f, fill = false),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                changedNote?.let { Text(text = " · " + it.setApart(), maxLines = 1) }
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            wide = true,
        ) {
            fun closeThen(action: () -> Unit) {
                expanded = false
                action()
            }
            actions.presets.forEach { preset ->
                val isCurrent = preset.id == actions.currentPresetId
                DropdownMenuItem(
                    label = listOfNotNull(preset.displayName(), changedNote.takeIf { isCurrent }).joinToLine(),
                    onClick = { closeThen { actions.onApply(preset.id) } },
                    icon = if (isCurrent && !actions.currentPresetChanged) {
                        MaterialSymbols.Rounded.Check
                    } else {
                        MaterialSymbols.Rounded.Bookmark
                    },
                    trailing = if (actions.canDelete(preset.id)) {
                        {
                            Row {
                                IconButton(
                                    icon = MaterialSymbols.Rounded.Edit,
                                    contentDescription = stringResource(MR.strings.action_edit),
                                    onClick = { closeThen { actions.onEdit(preset.id) } },
                                )
                                IconButton(
                                    icon = MaterialSymbols.Rounded.Delete,
                                    contentDescription = stringResource(MR.strings.action_delete),
                                    onClick = { closeThen { actions.onDelete(preset.id) } },
                                )
                            }
                        }
                    } else {
                        null
                    },
                )
            }
            val onUpdateCurrent = actions.onUpdateCurrent
            val onSaveAsNew = actions.onSaveAsNew
            val currentName = actions.currentPresetName
            if (actions.presets.isNotEmpty() && (onSaveAsNew != null || onUpdateCurrent != null)) {
                DropdownMenuDivider()
            }
            if (onUpdateCurrent != null && currentName != null) {
                DropdownMenuItem(
                    label = stringResource(MR.strings.browse_feed_update_current_preset, currentName),
                    onClick = { closeThen { onUpdateCurrent() } },
                    icon = MaterialSymbols.Rounded.Save,
                    enabled = canSave,
                )
            }
            if (onSaveAsNew != null) {
                DropdownMenuItem(
                    label = stringResource(MR.strings.browse_feed_save_as_new_preset),
                    onClick = { closeThen { onSaveAsNew() } },
                    icon = MaterialSymbols.Rounded.BookmarkAdd,
                    enabled = canSave,
                )
            }
        }
    }
}

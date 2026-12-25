package eu.kanade.presentation.entry.about

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.chip.ChipRow
import app.katari.presentation.kit.chip.SuggestionChip
import app.katari.presentation.kit.menu.ContextMenuBox
import app.katari.presentation.kit.menu.DropdownMenu
import app.katari.presentation.kit.theme.KatariTheme

/** An entry's genres; pressing one offers to search for it or copy it. */
@Composable
internal fun EntryTags(
    tags: List<String>,
    onTagSearch: (String) -> Unit,
    onCopyTagToClipboard: (tag: String) -> Unit,
) {
    Box(
        modifier = Modifier
            // Chips keep their own touch margin, so these pads only add what the margin lacks.
            .padding(top = KatariTheme.spacing.l, bottom = KatariTheme.spacing.s)
            .fillMaxWidth(),
    ) {
        var showMenu by remember { mutableStateOf(false) }
        var tagSelected by remember { mutableStateOf("") }
        DropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false },
        ) {
            SearchAndCopyItems(tagSelected, onSearch = onTagSearch, onCopy = onCopyTagToClipboard)
        }
        val onTagClick = { tag: String ->
            tagSelected = tag
            showMenu = true
        }
        ChipRow(wrap = true) {
            tags.forEach { tag ->
                ContextMenuBox(menu = { SearchAndCopyItems(tag, onTagSearch, onCopyTagToClipboard) }) {
                    SuggestionChip(label = tag, onClick = { onTagClick(tag) })
                }
            }
        }
    }
}

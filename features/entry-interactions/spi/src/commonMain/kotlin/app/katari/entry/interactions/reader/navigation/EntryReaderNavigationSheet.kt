package app.katari.entry.interactions.reader.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.core.platform.currentPlatformContext
import app.katari.entry.interactions.child.EntryChildProgressLabel
import app.katari.entry.interactions.child.resolve
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.roundedfilled.PlayArrow
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.focus.firstKeyLandsHere
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.layout.ScreenFrame
import app.katari.presentation.kit.list.ChapterRow
import app.katari.presentation.kit.list.rowGroupItems
import app.katari.presentation.kit.sheet.Sheet
import app.katari.presentation.kit.sheet.SheetHeader
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

data class EntryReaderNavigationRow<T>(
    val item: T,
    val title: String,
    /** Set for a chapter whose [title] doesn't say its number. */
    val number: String? = null,
    val read: Boolean? = null,
    val bookmark: Boolean = false,
    val progressLabel: EntryChildProgressLabel? = null,
    /** Set while the listed chapters are in several languages. */
    val language: String? = null,
    /** Set while the listed chapters come from several groups, whose releases of one chapter otherwise look alike. */
    val scanlator: String? = null,
    val depth: Int = 0,
    val hasMusic: Boolean = false,
)

/** Shared table-of-contents surface for built-in readers. */
@Composable
fun <T> EntryReaderNavigationSheet(
    visible: Boolean,
    rows: List<EntryReaderNavigationRow<T>>,
    selectedIndex: Int,
    onItemClick: (T) -> Unit,
    onDismissRequest: () -> Unit,
) {
    if (!visible) return

    Sheet(
        onDismissRequest = onDismissRequest,
        frame = ScreenFrame.Wide,
        capHeight = true,
    ) {
        Column {
            SheetHeader(title = stringResource(MR.strings.reader_table_of_contents))
            RowList(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                currentRow = selectedIndex.takeIf { it in rows.indices },
                contentPadding = PaddingValues(bottom = KatariTheme.spacing.m),
            ) {
                rowGroupItems(rows.indices.toList(), done = { rows[it].read == true }) { index ->
                    val row = rows[index]
                    val selected = index == selectedIndex
                    ChapterRow(
                        title = row.title,
                        read = row.read,
                        bookmark = row.bookmark,
                        onClick = {
                            onItemClick(row.item)
                            onDismissRequest()
                        },
                        modifier = (if (selected) Modifier.firstKeyLandsHere() else Modifier).fillMaxWidth(),
                        number = row.number,
                        progress = row.progressLabel?.resolve(currentPlatformContext()),
                        scanlator = row.scanlator,
                        language = row.language,
                        selected = selected,
                        depth = row.depth,
                        hasMusic = row.hasMusic,
                        wholeTitle = true,
                        trailing = if (selected) {
                            {
                                Icon(
                                    imageVector = MaterialSymbols.RoundedFilled.PlayArrow,
                                    contentDescription = null,
                                    tone = ContentTone.Primary,
                                )
                            }
                        } else {
                            null
                        },
                    )
                }
            }
        }
    }
}

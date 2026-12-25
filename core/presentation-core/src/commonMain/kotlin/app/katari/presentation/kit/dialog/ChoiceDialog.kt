package app.katari.presentation.kit.dialog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.field.SearchField
import app.katari.presentation.kit.focus.firstKeyLandsHere
import app.katari.presentation.kit.layout.BoxWithConstraints
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.layout.RowListScope
import app.katari.presentation.kit.list.rowGroupItems
import app.katari.presentation.kit.sheet.LocalSheetColumns
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.window.WindowWidth
import app.katari.presentation.kit.window.currentWindowLayout
import app.katari.presentation.kit.window.surfaceWidths
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * A dialog that asks to pick from [options], such as a list setting's values, the categories an update includes or the
 * scanlators a chapter list hides. [option] draws each one, usually as a `ChoiceRow`, `CheckRow` or `TriStateRow`, and
 * [text] explains the choice above them. While the options fit in a dialog of the usual width it is that dialog; from an
 * expanded window on, where they would scroll in it, it widens to a panel and the options run across its columns, then
 * down, so a list that still scrolls only scrolls down. With [FILTER_FIELD_MIN_OPTIONS] or more options, a filter field
 * above them narrows them to those whose [optionLabel] holds what is typed; while the on-screen keyboard leaves a short
 * window little of the list, the title, the text and the buttons step aside and [confirm] sits beside the field.
 * The list opens with [startAt] in view, such as a category made since the choice began. [footer] follows the options,
 * such as a field for a value of one's own.
 */
@Composable
fun <T> ChoiceDialog(
    title: String,
    options: List<T>,
    optionLabel: (T) -> String,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    text: String? = null,
    confirm: DialogAction? = null,
    dismiss: DialogAction? = null,
    neutral: DialogAction? = null,
    optionKey: ((T) -> Any)? = null,
    startAt: T? = null,
    footer: (RowListScope.() -> Unit)? = null,
    option: @Composable (T) -> Unit,
) {
    val window = currentWindowLayout()
    val widths = window.surfaceWidths
    val filterable = options.size >= FILTER_FIELD_MIN_OPTIONS
    var query by rememberSaveable { mutableStateOf("") }
    val shown = query.trim().let { typed ->
        if (typed.isEmpty()) options else options.filter { optionLabel(it).contains(typed, ignoreCase = true) }
    }
    val panel = window.width >= WindowWidth.Expanded &&
        optionsHeight(options.size, filterable, text != null) > window.size.height - DialogWindowMargins
    Dialog(
        onDismissRequest = onDismissRequest,
        title = title,
        confirm = confirm,
        maxWidth = if (panel) widths.panel else widths.dialog,
        modifier = modifier,
        dismiss = dismiss,
        neutral = neutral,
        onlyContentWhileTyping = filterable,
    ) {
        val typing = filterable && typingLeavesLittleRoom()
        Column {
            if (text != null && !typing) {
                Text(text, modifier = Modifier.padding(bottom = KatariTheme.spacing.l))
            }
            if (filterable) {
                Row(
                    modifier = Modifier.padding(bottom = KatariTheme.spacing.m),
                    horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SearchField(
                        query = query,
                        onQueryChange = { query = it },
                        placeholder = stringResource(MR.strings.action_filter),
                        modifier = Modifier.weight(1f),
                    )
                    if (typing && confirm != null) ActionButton(confirm, ButtonStyle.Filled)
                }
            }
            BoxWithConstraints {
                val columns = if (panel) (maxWidth / ChoiceColumnMinWidth).toInt().coerceAtLeast(1) else 1
                val startRow = startAt?.let(options::indexOf)
                // Already there in the first layout, where the keyboard's frame goes to an option as the dialog opens
                val state = rememberLazyListState(initialFirstVisibleItemIndex = (startRow ?: 0) / columns)
                CompositionLocalProvider(LocalSheetColumns provides columns) {
                    DialogScrollEdges(state) {
                        RowList(state = state, currentRow = startRow) {
                            rowGroupItems(shown, key = optionKey) {
                                if (it == startAt) {
                                    Box(Modifier.firstKeyLandsHere(), propagateMinConstraints = true) { option(it) }
                                } else {
                                    option(it)
                                }
                            }
                            footer?.invoke(this)
                        }
                    }
                }
            }
        }
    }
}

/** About how tall a dialog of [count] options is: its rows at their usual height, and the title, text, field and buttons. */
private fun optionsHeight(count: Int, filterable: Boolean, hasText: Boolean): Dp =
    OptionRowHeight * count + DialogChrome + (if (filterable) FilterFieldHeight else 0.dp) +
        (if (hasText) TextHeight else 0.dp)

private const val FILTER_FIELD_MIN_OPTIONS = 20

// A comfortable row: its padding above and below, and a line of text or a control
private val OptionRowHeight = 56.dp

// The dialog's padding, title and buttons
private val DialogChrome = 200.dp
private val FilterFieldHeight = 64.dp
private val TextHeight = 56.dp

// The room a dialog window keeps above and below it
private val DialogWindowMargins = 96.dp

// An option's control and a few words still sit on one line at this width
private val ChoiceColumnMinWidth = 280.dp

package app.katari.presentation.kit.dialog

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.field.SearchField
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
 * above them narrows them to those whose [optionLabel] holds what is typed. [footer] follows the options, such as a field
 * for a value of one's own.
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
    ) {
        Column {
            text?.let { Text(it, modifier = Modifier.padding(bottom = KatariTheme.spacing.l)) }
            if (filterable) {
                SearchField(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = stringResource(MR.strings.action_filter),
                    modifier = Modifier.padding(bottom = KatariTheme.spacing.m),
                )
            }
            BoxWithConstraints {
                val columns = if (panel) (maxWidth / ChoiceColumnMinWidth).toInt().coerceAtLeast(1) else 1
                val state = rememberLazyListState()
                CompositionLocalProvider(LocalSheetColumns provides columns) {
                    DialogScrollEdges(state) {
                        RowList(state = state) {
                            rowGroupItems(shown, key = optionKey) { option(it) }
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

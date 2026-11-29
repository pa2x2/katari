package app.katari.entry.interactions.book.document.reader.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.katari.entry.viewer.settings.ViewerSettingBinding
import app.katari.entry.viewer.settings.ui.binding.ViewerSettingChipsRow
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** How progress is drawn, offered while it is shown and [available] for the reading mode. */
@Composable
internal fun BookDocumentReaderProgressStyleSettings(
    showProgressBinding: ViewerSettingBinding<Boolean>,
    styleBinding: ViewerSettingBinding<BookDocumentReaderProgressStyle>,
    available: Boolean,
) {
    val showProgressSetting by showProgressBinding.state.collectAsState()
    AnimatedVisibility(visible = showProgressSetting.effectiveValue && available) {
        ViewerSettingChipsRow(
            title = stringResource(MR.strings.pref_book_document_reader_reading_progress_style),
            binding = styleBinding,
            values = BookDocumentReaderProgressStyle.entries,
            label = { it.label() },
        )
    }
}

@Composable
private fun BookDocumentReaderProgressStyle.label(): String = stringResource(
    when (this) {
        BookDocumentReaderProgressStyle.EDGE_FILL_RAIL ->
            MR.strings.book_document_reader_progress_edge_fill_rail
        BookDocumentReaderProgressStyle.EDGE_POSITION_MARKER ->
            MR.strings.book_document_reader_progress_edge_position_marker
        BookDocumentReaderProgressStyle.BOTTOM_HAIRLINE ->
            MR.strings.book_document_reader_progress_bottom_hairline
        BookDocumentReaderProgressStyle.PERCENTAGE ->
            MR.strings.book_document_reader_progress_percentage
    },
)

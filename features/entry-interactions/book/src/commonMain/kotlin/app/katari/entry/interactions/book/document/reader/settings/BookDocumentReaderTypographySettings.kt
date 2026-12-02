package app.katari.entry.interactions.book.document.reader.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import app.katari.entry.interactions.reader.settings.BookDocumentFirstLineIndent
import app.katari.entry.interactions.reader.settings.BookDocumentLetterSpacing
import app.katari.entry.interactions.reader.settings.BookDocumentLineSpacing
import app.katari.entry.interactions.reader.settings.BookDocumentMargins
import app.katari.entry.interactions.reader.settings.BookDocumentParagraphSpacing
import app.katari.entry.interactions.reader.settings.BookDocumentTextAlignment
import app.katari.entry.interactions.reader.settings.BookDocumentWordSpacing
import app.katari.entry.viewer.settings.ui.binding.ViewerSettingChipsRow
import app.katari.presentation.kit.chip.FilterChip
import app.katari.presentation.kit.list.ChipsRow
import dev.icerock.moko.resources.StringResource
import kotlinx.coroutines.launch
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun BookDocumentReaderTypographySettings(bindings: BookDocumentReaderSettingBindings) {
    ViewerSettingChipsRow(
        title = stringResource(MR.strings.pref_book_document_reader_line_spacing),
        binding = bindings.lineSpacing,
        values = BookDocumentLineSpacing.entries,
        label = { stringResource(it.stringRes) },
    )
    ViewerSettingChipsRow(
        title = stringResource(MR.strings.pref_book_document_reader_paragraph_spacing),
        binding = bindings.paragraphSpacing,
        values = BookDocumentParagraphSpacing.entries,
        label = { stringResource(it.stringRes) },
    )
    ViewerSettingChipsRow(
        title = stringResource(MR.strings.pref_book_document_reader_first_line_indent),
        binding = bindings.firstLineIndent,
        values = BookDocumentFirstLineIndent.entries,
        label = { stringResource(it.stringRes) },
    )
    ViewerSettingChipsRow(
        title = stringResource(MR.strings.pref_book_document_reader_letter_spacing),
        binding = bindings.letterSpacing,
        values = BookDocumentLetterSpacing.entries,
        label = { stringResource(it.stringRes) },
    )
    ViewerSettingChipsRow(
        title = stringResource(MR.strings.pref_book_document_reader_word_spacing),
        binding = bindings.wordSpacing,
        values = BookDocumentWordSpacing.entries,
        label = { stringResource(it.stringRes) },
    )
    ViewerSettingChipsRow(
        title = stringResource(MR.strings.pref_book_document_reader_margins),
        binding = bindings.margins,
        values = BookDocumentMargins.entries,
        label = { stringResource(it.stringRes) },
    )
    ViewerSettingChipsRow(
        title = stringResource(MR.strings.pref_book_document_reader_text_alignment),
        binding = bindings.textAlignment,
        values = BookDocumentTextAlignment.entries,
        label = { stringResource(it.stringRes) },
    )
}

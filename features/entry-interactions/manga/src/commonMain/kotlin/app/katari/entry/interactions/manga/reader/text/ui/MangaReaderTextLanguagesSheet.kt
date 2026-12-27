package app.katari.entry.interactions.manga.reader.text.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.entry.interactions.manga.reader.text.session.MangaReaderTextState
import app.katari.entry.interactions.newchapters.EntryNewChapterWork
import app.katari.entry.interactions.newchapters.choiceDescription
import app.katari.entry.interactions.newchapters.choiceLabel
import app.katari.entry.interactions.newchapters.statusLabel
import app.katari.entry.interactions.newchapters.statusWarns
import app.katari.entry.translation.ui.newchapters.TranslationNotSetUpRow
import app.katari.language.api.name.displayName
import app.katari.presentation.kit.control.SegmentedButtons
import app.katari.presentation.kit.layout.ScreenFrame
import app.katari.presentation.kit.list.ControlRow
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.RowGroupGap
import app.katari.presentation.kit.list.RowGroupNote
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.list.TitleChoiceMark
import app.katari.presentation.kit.sheet.Sheet
import app.katari.presentation.kit.sheet.SheetHeader
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.TextRole
import tachiyomi.domain.library.model.EntryRuleMode
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The languages translate mode uses for the series, each opening its picker, and whether the series' new chapters are
 * translated in the background; [translateNewChapters] is null when they cannot be.
 */
@Composable
internal fun MangaReaderTextLanguagesSheet(
    pageLanguage: String,
    target: String?,
    translateNewChapters: EntryNewChapterWork?,
    translationNotSetUp: Boolean,
    onChoosePageLanguage: () -> Unit,
    onChooseTarget: () -> Unit,
    onTranslateNewChaptersChange: (EntryRuleMode) -> Unit,
    onSetUpTranslation: () -> Unit,
    onDismiss: () -> Unit,
) {
    Sheet(onDismissRequest = onDismiss, frame = ScreenFrame.Wide) {
        Column {
            val title = stringResource(MR.strings.reader_text_languages)
            SheetHeader(title, titleSuffix = { TitleChoiceMark(title, TextRole.SheetTitle) })
            RowGroup {
                row {
                    SettingsRow(
                        title = stringResource(MR.strings.reader_text_page_language),
                        subtitle = pageLanguage,
                        onClick = onChoosePageLanguage,
                    )
                }
                row {
                    SettingsRow(
                        title = stringResource(MR.strings.translation_translate_to),
                        subtitle = target ?: stringResource(MR.strings.translation_choose_target_language),
                        onClick = onChooseTarget,
                    )
                }
            }
            RowGroupNote(stringResource(MR.strings.reader_text_page_language_rereads))
            if (translateNewChapters != null) {
                RowGroup {
                    row {
                        ControlRow(
                            title = stringResource(MR.strings.translate_new_chapters),
                            supportingText = stringResource(translateNewChapters.statusLabel),
                            supportingTone = if (translateNewChapters.statusWarns) {
                                ContentTone.Warning
                            } else {
                                ContentTone.Secondary
                            },
                        ) {
                            SegmentedButtons(
                                options = EntryRuleMode.entries,
                                selected = translateNewChapters.mode,
                                onSelect = onTranslateNewChaptersChange,
                                label = { stringResource(it.choiceLabel) },
                                description = { stringResource(it.choiceDescription) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    if (translationNotSetUp) row { TranslationNotSetUpRow(onSetUpTranslation) }
                }
            }
            RowGroupGap()
        }
    }
}

/** The language pages are read in, with where it comes from when that is not obvious. */
@Composable
internal fun mangaPageLanguageSummary(state: MangaReaderTextState): String {
    val language = state.language?.displayName() ?: return stringResource(MR.strings.reader_text_page_language_unknown)
    val declared = state.declaredLanguage
    return when {
        !state.languageKept && declared != null -> stringResource(
            MR.strings.reader_text_page_language_from_source,
            language,
        )
        declared != null && declared != state.language ->
            stringResource(MR.strings.reader_text_page_language_source_lists, language, declared.displayName())
        state.languageKept -> stringResource(MR.strings.translation_language_this_series, language)
        else -> language
    }
}

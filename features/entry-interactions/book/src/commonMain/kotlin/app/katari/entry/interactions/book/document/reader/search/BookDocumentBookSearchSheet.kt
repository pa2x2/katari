package app.katari.entry.interactions.book.document.reader.search

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.list.RowGroupHeader
import app.katari.presentation.kit.list.RowGroupItem
import app.katari.presentation.kit.list.RowGroupPosition
import app.katari.presentation.kit.list.SearchResultRow
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.sheet.Sheet
import app.katari.presentation.kit.sheet.SheetHeader
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Searches the book's downloaded chapters for [query] and lists what it finds, chapter by chapter, as it goes. The
 * matches of a book of [oneChapter] are one list.
 */
@Composable
internal fun BookDocumentBookSearchSheet(
    query: String,
    oneChapter: Boolean,
    bookSearch: BookDocumentBookSearch,
    onResultClick: (BookDocumentBookSearchResult) -> Unit,
    onDismissRequest: () -> Unit,
) {
    var progress by remember(query) { mutableStateOf<BookDocumentBookSearchProgress?>(null) }
    LaunchedEffect(query) {
        bookSearch.search(query).collect { progress = it }
    }
    Sheet(onDismissRequest = onDismissRequest, capHeight = true) {
        Column {
            SheetHeader(
                title = stringResource(
                    if (oneChapter) {
                        MR.strings.book_reader_search_all_matches
                    } else {
                        MR.strings.book_reader_search_all_chapters
                    },
                ),
            )
            RowList(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                contentPadding = PaddingValues(bottom = KatariTheme.spacing.m),
            ) {
                item(key = STATUS_ROW) {
                    SettingsRow(
                        title = if (oneChapter) progress.oneChapterStatusText() else progress.statusText(),
                        subtitle = if (oneChapter) {
                            null
                        } else {
                            stringResource(MR.strings.book_reader_search_all_downloaded)
                        },
                    )
                }
                progress?.chapters.orEmpty().forEach { chapter ->
                    if (!oneChapter) {
                        item(key = "chapter:${chapter.chapter.id}") {
                            RowGroupHeader(
                                text = chapter.chapter.name,
                                trailing = {
                                    Text(
                                        pluralStringResource(
                                            MR.plurals.book_reader_search_matches,
                                            chapter.matchCount,
                                            chapter.matchCount,
                                        ),
                                        role = TextRole.Supporting,
                                        tone = ContentTone.Secondary,
                                    )
                                },
                            )
                        }
                    }
                    itemsIndexed(
                        chapter.results,
                        key = { _, result ->
                            "result:${chapter.chapter.id}:${result.resourceId}:${result.match.start}"
                        },
                    ) { index, result ->
                        RowGroupItem(position = RowGroupPosition.of(index, chapter.results.size)) {
                            SearchResultRow(
                                excerpt = result.excerpt.text,
                                matchStart = result.excerpt.matchStart,
                                matchEnd = result.excerpt.matchEnd,
                                onClick = { onResultClick(result) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BookDocumentBookSearchProgress?.statusText(): String = when {
    this == null -> stringResource(MR.strings.book_reader_search_all_starting)
    !done -> stringResource(MR.strings.book_reader_search_all_searching, searched + 1, total)
    chapters.isEmpty() -> stringResource(MR.strings.book_reader_search_all_none)
    else -> stringResource(
        MR.strings.book_reader_search_all_found,
        pluralStringResource(MR.plurals.book_reader_search_matches, matchCount, matchCount),
        pluralStringResource(MR.plurals.book_reader_search_chapters, chapters.size, chapters.size),
    )
}

@Composable
private fun BookDocumentBookSearchProgress?.oneChapterStatusText(): String = when {
    this == null || !done -> stringResource(MR.strings.book_reader_search_all_starting)
    chapters.isEmpty() -> stringResource(MR.strings.book_reader_search_none)
    else -> pluralStringResource(MR.plurals.book_reader_search_matches, matchCount, matchCount)
}

private const val STATUS_ROW = "status"

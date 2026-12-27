package app.katari.entry.interactions.book.document.reader.settings

import app.katari.entry.interactions.book.publication.BookReadingDirection
import app.katari.entry.interactions.reader.settings.BookDocumentReadingMode
import app.katari.entry.viewer.settings.ResolvedViewerSetting
import app.katari.entry.viewer.settings.ViewerSettingBinding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/**
 * The reading mode as the open book turns its pages. A book that declares its page direction, such as a Japanese EPUB
 * that turns right to left, turns that way in the sideways paged modes unless the title has a reading mode of its own
 * or its source suggests one; [verticalText] turns every paged mode right to left, those too, since its columns run
 * that way. The result stands in for the profile's value while the book is open, so everything that reads the mode,
 * the pages and the Reading tab alike, sees the mode in effect, and the tile marked default, which a title returns to
 * when its own mode is dropped, is the one the book turns. [bookDirection] is the direction the open book declares,
 * null while none is open or it declares none. The profile's own value, which the app's settings show, is left alone.
 */
internal class BookDocumentBookReadingMode(
    private val binding: ViewerSettingBinding<BookDocumentReadingMode>,
    bookDirection: StateFlow<BookReadingDirection?>,
    verticalText: StateFlow<Boolean>,
    scope: CoroutineScope,
) : ViewerSettingBinding<BookDocumentReadingMode> by binding {
    override val state: StateFlow<ResolvedViewerSetting<BookDocumentReadingMode>> =
        combine(binding.state, bookDirection, verticalText, ::inBook)
            .stateIn(
                scope,
                SharingStarted.Eagerly,
                inBook(binding.state.value, bookDirection.value, verticalText.value),
            )
}

private fun inBook(
    setting: ResolvedViewerSetting<BookDocumentReadingMode>,
    direction: BookReadingDirection?,
    vertical: Boolean,
): ResolvedViewerSetting<BookDocumentReadingMode> {
    if (direction == null && !vertical) return setting
    val inherited = setting.profileDefault.turnedBy(direction, vertical)
    val suggested = setting.suggestedValue?.turnedBy(direction = null, vertical)
    return setting.copy(
        effectiveValue = setting.entryOverride?.turnedBy(direction = null, vertical) ?: suggested ?: inherited,
        profileValue = inherited,
        suggestedValue = suggested,
    )
}

private fun BookDocumentReadingMode.turnedBy(
    direction: BookReadingDirection?,
    vertical: Boolean,
): BookDocumentReadingMode = when {
    this == BookDocumentReadingMode.SCROLL -> this
    vertical -> BookDocumentReadingMode.PAGED_RTL
    !isHorizontallyPaged || direction == null -> this
    direction == BookReadingDirection.LEFT_TO_RIGHT -> BookDocumentReadingMode.PAGED_LTR
    else -> BookDocumentReadingMode.PAGED_RTL
}

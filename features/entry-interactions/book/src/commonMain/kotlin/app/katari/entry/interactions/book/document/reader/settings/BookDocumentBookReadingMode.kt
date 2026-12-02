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
 * The reading mode as the open book turns its pages: a book that declares its page direction, such as a Japanese
 * EPUB that turns right to left, turns that way in the sideways paged modes unless the title has a reading mode of its
 * own. The book's direction stands in for the profile's value while it is open, so everything that reads the mode, the
 * pages and the Reading tab alike, sees the mode in effect, and the tile marked default, which a title returns to
 * when its own mode is dropped, is the one the book turns. [bookDirection] is the direction the open book declares,
 * null while none is open or it declares none. The profile's own value, which the app's settings show, is left alone.
 */
internal class BookDocumentBookReadingMode(
    private val binding: ViewerSettingBinding<BookDocumentReadingMode>,
    bookDirection: StateFlow<BookReadingDirection?>,
    scope: CoroutineScope,
) : ViewerSettingBinding<BookDocumentReadingMode> by binding {
    override val state: StateFlow<ResolvedViewerSetting<BookDocumentReadingMode>> =
        combine(binding.state, bookDirection, ::inBook)
            .stateIn(scope, SharingStarted.Eagerly, inBook(binding.state.value, bookDirection.value))
}

private fun inBook(
    setting: ResolvedViewerSetting<BookDocumentReadingMode>,
    direction: BookReadingDirection?,
): ResolvedViewerSetting<BookDocumentReadingMode> {
    if (direction == null || !setting.profileDefault.isHorizontallyPaged) return setting
    val turned = when (direction) {
        BookReadingDirection.LEFT_TO_RIGHT -> BookDocumentReadingMode.PAGED_LTR
        BookReadingDirection.RIGHT_TO_LEFT -> BookDocumentReadingMode.PAGED_RTL
    }
    return setting.copy(effectiveValue = setting.entryOverride ?: turned, profileValue = turned)
}

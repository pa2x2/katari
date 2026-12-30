package app.katari.entry.interactions.book.format.html.prosechapter

import app.katari.book.api.BookContentDescriptor

internal object HtmlProseChapterContract {
    const val FORMAT = "text/html"
    const val PROFILE = "prose-chapter"
    const val PROTECTION = "none"

    const val MAX_RAW_BYTES = 4 * 1024 * 1024
    const val MAX_CANONICAL_UTF16 = 2_000_000
    const val MAX_DOM_NODES = 100_000
    const val MAX_BLOCKS = 20_000

    // Past these the chapter still opens: deeper elements are flattened, and later rules and declarations ignored.
    const val MAX_DOM_DEPTH = 128
    const val MAX_BOX_DEPTH = 16
    const val MAX_NESTED_CONTENTS = 8
    const val MAX_CSS_RULES = 10_000
    const val MAX_CSS_DECLARATIONS_PER_RULE = 512

    val descriptor = BookContentDescriptor(
        format = FORMAT,
        profile = PROFILE,
        protection = PROTECTION,
    )

    fun supports(candidate: BookContentDescriptor): Boolean = candidate == descriptor
}

internal class HtmlProseLimitExceededException(message: String) : IllegalArgumentException(message)

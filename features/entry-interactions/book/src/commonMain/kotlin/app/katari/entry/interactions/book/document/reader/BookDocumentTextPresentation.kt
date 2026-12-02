package app.katari.entry.interactions.book.document.reader

import app.katari.entry.interactions.book.document.model.BookDocumentInlineStyleRange
import app.katari.entry.interactions.book.document.model.BookDocumentTextDirection
import app.katari.entry.interactions.book.document.model.BookDocumentTextTransform
import app.katari.entry.interactions.book.document.reader.hyphenation.SOFT_HYPHEN
import kotlin.math.roundToInt

/**
 * Display-only bidi isolates, word spacing, room beside readings, soft hyphens and case transforms, with source offsets retained for links, styles and
 * clean selection text. Case transforms map one character to one, so they move no offset.
 */
internal class BookDocumentTextPresentation(
    val text: String,
    val insertedOffsets: Set<Int> = emptySet(),
    private val starts: IntArray? = null,
    private val ends: IntArray? = null,
) {
    fun start(offset: Int): Int = starts?.get(offset.coerceIn(starts.indices)) ?: offset.coerceIn(0, text.length)
    fun end(offset: Int): Int = ends?.get(offset.coerceIn(ends.indices)) ?: offset.coerceIn(0, text.length)

    /** Offset in the source text of [displayOffset] in [text], leaving out the characters the reader adds. */
    fun source(displayOffset: Int): Int = displayOffset - insertedOffsets.count { it < displayOffset }
}

/**
 * [wordSpace] goes with every space between words, widening it: text layout has no word spacing of its own, and a style
 * that widens the spaces alone would split the text into a style run per word, which Android neither hyphenates nor
 * justifies right. A line hangs these spaces past its end, as it does the space they come before. A soft hyphen goes
 * before each of [softHyphens], offsets in [source] where a word may break. With [readings] shown, a base whose reading
 * is wider than it gets spaces on both sides, so its reading has room over them and readings next to each other don't
 * run together; spaces rather than letter spacing, which Android puts on both sides of each letter and Skia after it.
 */
internal fun bookDocumentTextPresentation(
    source: String,
    styles: List<BookDocumentInlineStyleRange>,
    blockTransform: BookDocumentTextTransform?,
    wordSpace: String,
    softHyphens: IntArray,
    readings: Boolean,
): BookDocumentTextPresentation {
    val text = source.transformedCase(styles, blockTransform)
    val directions = styles.withIndex().filter { it.value.style.direction != null }
    val spacesWords = wordSpace.isNotEmpty() && WORD_SEPARATOR in text
    val readingRoom = if (readings) readingRoom(styles, text.length) else emptyMap()
    if (directions.isEmpty() && !spacesWords && softHyphens.isEmpty() && readingRoom.isEmpty()) {
        return BookDocumentTextPresentation(text)
    }
    val starts = IntArray(text.length + 1)
    val ends = IntArray(text.length + 1)
    val inserted = linkedSetOf<Int>()
    val display = StringBuilder()
    var active = emptyList<IndexedValue<BookDocumentInlineStyleRange>>()
    var nextSoftHyphen = 0
    val boundaries = directions.flatMapTo(mutableSetOf(0, text.length)) {
        listOf(it.value.start.coerceIn(0, text.length), it.value.endExclusive.coerceIn(0, text.length))
    }
    text.forEachIndexed { index, character ->
        if (character == '\n' || character == '\r' || character == '\u2029') {
            boundaries += index
            boundaries += index + 1
        }
    }
    fun insert(character: Char) {
        inserted += display.length
        display.append(character)
    }
    for (offset in 0..text.length) {
        ends[offset] = display.length
        if (offset in boundaries) {
            // Outer spans open first. Parser ranges are emitted child-first, including coincident bounds.
            val paragraphBreak = when (text.getOrNull(offset)) {
                '\n', '\r', '\u2029' -> true
                else -> false
            }
            val next = directions.filter {
                !paragraphBreak && offset >= it.value.start &&
                    offset < it.value.endExclusive.coerceAtMost(text.length)
            }
                .sortedWith(
                    compareBy<IndexedValue<BookDocumentInlineStyleRange>> { it.value.start }
                        .thenByDescending { it.value.endExclusive }.thenByDescending { it.index },
                )
            val shared = active.zip(next).takeWhile { (old, new) -> old.index == new.index }.size
            repeat(active.size - shared) { insert('\u2069') }
            next.drop(shared).forEach {
                insert(if (it.value.style.direction == BookDocumentTextDirection.RIGHT_TO_LEFT) '\u2067' else '\u2066')
            }
            active = next
        }
        // Before the space, which a line may end after: after it, the next line would start with it.
        if (spacesWords && text.getOrNull(offset) == WORD_SEPARATOR) wordSpace.forEach(::insert)
        readingRoom[offset]?.let { spaces -> SIX_PER_EM_SPACE.repeat(spaces).forEach(::insert) }
        while (nextSoftHyphen < softHyphens.size && softHyphens[nextSoftHyphen] <= offset) {
            if (softHyphens[nextSoftHyphen++] == offset) insert(SOFT_HYPHEN)
        }
        starts[offset] = display.length
        if (offset < text.length) display.append(text[offset])
    }
    return BookDocumentTextPresentation(display.toString(), inserted, starts, ends)
}

/**
 * How many six-per-em spaces go before each offset of a text [length] long so that each reading in [styles] wider than
 * its base has half the difference on either side. Both are taken as full-width, one em per base character and half an
 * em per reading character, as Japanese text and its kana readings are.
 */
private fun readingRoom(styles: List<BookDocumentInlineStyleRange>, length: Int): Map<Int, Int> = buildMap {
    styles.forEach { range ->
        val reading = range.style.reading ?: return@forEach
        val start = range.start.coerceIn(0, length)
        val end = range.endExclusive.coerceIn(start, length)
        val overhang = reading.length * BOOK_DOCUMENT_MARK_SCALE - (end - start)
        val spaces = (overhang / 2 * SPACES_PER_EM).roundToInt()
        if (spaces <= 0) return@forEach
        put(start, getOrElse(start) { 0 } + spaces)
        put(end, getOrElse(end) { 0 } + spaces)
    }
}

private const val SPACES_PER_EM = 6

// The space CSS word spacing widens; a no-break space is left alone, since the spaces added to it could end a line.
private const val WORD_SEPARATOR = ' '

// The innermost range with a transform wins over the block's; "none" can't be told apart from no transform here, so
// a range can't switch off its block's transform.
private fun String.transformedCase(
    styles: List<BookDocumentInlineStyleRange>,
    blockTransform: BookDocumentTextTransform?,
): String {
    val ranges = styles.filter { it.style.textTransform != null }
    if (blockTransform == null && ranges.isEmpty()) return this
    val transforms = arrayOfNulls<BookDocumentTextTransform>(length)
    if (blockTransform != null) transforms.fill(blockTransform)
    ranges.sortedWith(compareBy<BookDocumentInlineStyleRange> { it.start }.thenByDescending { it.endExclusive })
        .forEach { range ->
            for (index in range.start.coerceIn(0, length) until range.endExclusive.coerceIn(0, length)) {
                transforms[index] = range.style.textTransform
            }
        }
    return buildString(length) {
        this@transformedCase.forEachIndexed { index, character ->
            append(
                when (transforms[index]) {
                    BookDocumentTextTransform.UPPERCASE -> character.uppercaseChar()
                    BookDocumentTextTransform.LOWERCASE -> character.lowercaseChar()
                    BookDocumentTextTransform.CAPITALIZE ->
                        if (index == 0 || !this@transformedCase[index - 1].isLetterOrDigit()) {
                            character.titlecaseChar()
                        } else {
                            character
                        }
                    null -> character
                },
            )
        }
    }
}

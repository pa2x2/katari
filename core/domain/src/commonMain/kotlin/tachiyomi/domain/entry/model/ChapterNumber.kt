package tachiyomi.domain.entry.model

import app.katari.core.common.chapter.ChapterNumberText

/**
 * A chapter's number as [EntryChapter] keeps it: the [decimal] it is sorted, compared and counted by, -1 without one,
 * and the [text] its source writes where the decimal can't say it, such as 12a for 12.1.
 */
class ChapterNumber private constructor(val decimal: Double, val text: String?) {

    companion object {
        val NONE = ChapterNumber(decimal = -1.0, text = null)

        /** The number a source writes as [text]; [NONE] when it isn't one. */
        fun of(text: String?): ChapterNumber {
            val number = ChapterNumberText.normalize(text) ?: return NONE
            val decimal = ChapterNumberText.toDecimal(number)?.takeIf(ChapterNumberText::isKnown) ?: return NONE
            return ChapterNumber(decimal, number.takeIf { it != ChapterNumberText.of(decimal) })
        }

        /**
         * The number a backup or another device kept as [decimal] and [text]. The decimal decides: it may have changed
         * since the text was written, by a release that doesn't know the text.
         */
        fun of(decimal: Double, text: String?): ChapterNumber {
            val stored = of(ChapterNumberText.of(decimal))
            return of(text).takeIf { it.decimal == stored.decimal } ?: stored
        }
    }
}

/** A chapter's number as its source writes it, from how it's kept ([ChapterNumber]); null without one. */
fun chapterSourceNumber(decimal: Double, text: String?): String? = text ?: ChapterNumberText.of(decimal)

/** A chapter's number as shown: the [text] its source writes where there is one ([ChapterNumber.text]); null without one. */
fun chapterNumberLabel(decimal: Double, text: String?): String? =
    if (decimal < 0) null else text ?: formatChapterNumber(decimal)

val EntryChapter.numberLabel: String?
    get() = chapterNumberLabel(chapterNumber, numberText)

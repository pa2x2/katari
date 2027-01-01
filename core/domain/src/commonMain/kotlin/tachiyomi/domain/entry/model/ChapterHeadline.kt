package tachiyomi.domain.entry.model

import app.katari.core.common.chapter.ChapterNumberText
import tachiyomi.i18n.text.joinToLine

/**
 * A chapter's name as a list shows it: its [title], and the [number] taken out of it to show in the line under it.
 * [number] is null when the chapter has none or the title still says it.
 */
data class ChapterHeadline(val title: String, val number: String?)

/**
 * This chapter's name with its number apart: "Vol.2 Ch.12 - The Healer" is "Vol.2 · The Healer" and 12. Sources write
 * names in any way they like, so the number only leaves one that starts with a chapter label, says the number the
 * chapter is kept with and still has a title after it. Any other name stays whole, as cutting it could lose words.
 */
val EntryChapter.headline: ChapterHeadline
    get() {
        val whole = ChapterHeadline(name, number = null)
        val number = numberLabel ?: return whole
        // A regex takes a no-break space for a space on Android but not on the desktop
        val match = labelledName.matchEntire(name.replace('\u00A0', ' ').trim()) ?: return whole
        val label = numberGroups.firstNotNullOf { match.groups[it] }.value.replace(',', '.')
        val isOwnNumber = ChapterNumberText.normalize(label).equals(ChapterNumberText.normalize(number), true)
        if (!isOwnNumber) return whole
        val volume = match.groups["volume"]?.value
        val title = checkNotNull(match.groups["title"]).value
        return ChapterHeadline(listOfNotNull(volume, title).joinToLine(), number)
    }

/** What stands before the number, as the app itself writes it in each language and as sources shorten it. */
private val wordsBefore = listOf(
    "chapter", "chap", "ch", "episode", "épisode", "ep", "eps",
    "capítulo", "capitulo", "capìtulu", "capítol", "capitolo", "capitolul", "cap", "episodio", "episódio",
    "chapitre", "ĉapitro", "kapitel", "kap", "folge", "hoofdstuk", "aflevering", "kapittel", "kapitola", "kapitulli",
    "avsnitt", "luku", "jakso", "rozdział", "odcinek", "nodaļa", "skyrius", "poglavlje", "epizoda",
    "chương", "tập", "bab", "kabanata", "bölüm",
    "глава", "гл", "серия", "эпизод", "розділ", "серія", "епізод", "раздзел", "поглавље", "епизода",
    "κεφάλαιο", "επεισόδιο", "פרק", "פרקים", "الفصل", "الحلقة", "قسمت",
    "अध्याय", "अध्यायः", "অধ্যায়", "অধ্যায়", "அத்தியாயம்", "ตอนที่", "ตอน",
).joinToString("|", transform = Regex::escape)

private val wordsAfter = listOf("bölüm", "fejezet", "rész", "kapitulua", "тарау", "глава", "серия")
    .joinToString("|", transform = Regex::escape)

private const val NUMBER = """[0-9]+(?:[.,][0-9]+)?[a-z]?(?![\p{L}\p{N}])"""

// A hyphen and a full stop only part a label from a title with a space after them: "12-13" and "12.5" are numbers
private const val SEPARATOR = """(?:\s*[|:：~〜–—]\s*|\s+-+\s+|[-.]\s+)"""

// Web novels often put only a space there. A small letter reads on from the number, as in "Chapter 12 of the journal",
// and a lone letter belongs to it, as in "Chapter 12 B"
private const val SPACE_BEFORE_TITLE = """\s+(?=(?-i:[\p{Lu}\p{Lo}]).)"""

private const val VOLUME =
    """(?:(?:volume|vol|v|season|s|tome|tom|band|bd|том)\.?\s*[0-9]+(?:\.[0-9]+)?(?![\p{L}\p{N}])|第\s*[0-9]+\s*[巻卷季部])"""

private val numberGroups = listOf("word", "bare", "suffixed", "cjk")

private val labelledName = run {
    // "Chapter 12" and "Ch.12"
    val word = """(?:$wordsBefore)\.?\s*#?\s*(?<word>$NUMBER)"""
    // "12. fejezet"
    val suffixed = """(?<suffixed>[0-9]+(?:[.,][0-9]+)?)[.-]?\s*(?:$wordsAfter)"""
    // "12" and "#12", unless a word it belongs to follows
    val bare = """#?(?<bare>$NUMBER)(?!$SEPARATOR(?:$wordsBefore|$wordsAfter)(?!\p{L}))"""
    // "第12話", which needs nothing between it and the title
    val cjk = """第?\s*(?<cjk>[0-9]+(?:\.[0-9]+)?)\s*[章話话回集화](?:$SEPARATOR|\s*)"""
    // Another number first is the end of a range, such as "Ch. 12 - 13: The Healer"
    val title = """(?!$NUMBER(?:$SEPARATOR|$))(?<title>.*[\p{L}\p{N}].*)"""
    val label = """(?:$word(?:$SEPARATOR|$SPACE_BEFORE_TITLE)|(?:$suffixed|$bare)$SEPARATOR|$cjk)"""
    Regex(
        """(?:(?<volume>$VOLUME)[\s,|:–—-]*)?$label$title""",
        RegexOption.IGNORE_CASE,
    )
}

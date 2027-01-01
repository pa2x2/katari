package app.katari.gradle.uikit

import org.jetbrains.kotlin.com.intellij.psi.PsiElement
import org.jetbrains.kotlin.com.intellij.psi.util.PsiTreeUtil
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtDotQualifiedExpression
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtLiteralStringTemplateEntry
import org.jetbrains.kotlin.psi.KtNameReferenceExpression
import org.jetbrains.kotlin.psi.KtStringTemplateExpression

/*
 * Arabic is read from the right, with names, numbers and parts of a line in English between. A line put together in
 * code looks right in every other language and comes out in the wrong order there, which nobody sees who doesn't look
 * at the app in Arabic. Names that place by left and right are among the kit's own in UiKitNameRules.kt.
 */
private const val JOINED_LINE =
    "A line of parts is made with joinToLine, joinToSteps or joinToNames from tachiyomi.i18n.text, or setApart for a " +
        "part drawn by itself, which keep its order in a language written right to left; see .agents/skills/ui-kit"
private const val NOTE_IN_BRACKETS =
    "A name with a note in brackets is the text name_with_note, which keeps each apart from the other"
private const val FILLED_TEXT =
    "A text to fill in later is tachiyomi.i18n.text.FilledText, which keeps what fills it apart from the words around it"
private const val NUMBER_LOCALE =
    "Numbers people see are written in formatLocale(), since Arabic countries would get other digits than the rest " +
        "of the app; those a program reads, in Locale.ROOT"

// Between the parts of a line. A slash or a dash also stands between two figures, which keep their order by themselves
private val LINE_SEPARATORS = listOf(" · ", " → ", " • ", " — ", " – ", " + ")
private val LINE_MARKS = listOf("· ", " ·", "→ ", "• ")

// Nothing but what fills "$name ($note)"
private val NOTE = Regex("""^ \(\)$""")

private val NUMBER_FORMATS = Regex("""(java\.text\.)?(NumberFormat|DecimalFormat)\.get\w*Instance""")
private val FORMATTED_NUMBER = Regex("""%[\d$,.+-]*[dfeg]""")

// The server's pages are in English alone, and the texts module is where these helpers are
private val WITHOUT_APP_TEXTS = listOf("features/sync/server/", "core/i18n/", "tools/", "gradle/")

internal fun String.hasAppTexts(): Boolean = WITHOUT_APP_TEXTS.none(::startsWith)

/** Whether [content] has any of the calls [checkDirection] looks at, to parse no other file for it. */
internal fun mayMixDirections(content: String): Boolean =
    listOf("joinToString", "ResourceFormatted", "NumberFormat", ".format(").any(content::contains)

internal fun checkDirection(source: ParsedSource): List<UiKitFinding> {
    val calls = PsiTreeUtil.findChildrenOfType(source.kt, KtCallExpression::class.java)
    val joins = calls.filter { call ->
        call.name() == "joinToString" && call.valueArguments.any { argument ->
            val separator = (argument.getArgumentExpression() as? KtStringTemplateExpression)?.literal()
            separator in LINE_SEPARATORS
        }
    }
    val formatted = PsiTreeUtil.findChildrenOfType(source.kt, KtNameReferenceExpression::class.java)
        .filter { it.getReferencedName() == "ResourceFormatted" }
    val numbers = calls.filter { it.formatsInTheSystemLocale() }
    val joined = if (source.drawsUi()) source.templatesOf { text -> LINE_MARKS.any(text::contains) } else emptyList()
    val notes = if (source.drawsUi()) source.templatesOf(NOTE::containsMatchIn) else emptyList()
    return joins.map { source.finding(it, JOINED_LINE) } + joined.map { source.finding(it, JOINED_LINE) } +
        notes.map { source.finding(it, NOTE_IN_BRACKETS) } +
        formatted.map { source.finding(it, FILLED_TEXT) } + numbers.map { source.finding(it, NUMBER_LOCALE) }
}

/** Texts such as "$title · $author", in which the parts change places with each other. */
private fun ParsedSource.templatesOf(isMadeOfParts: (literal: String) -> Boolean): List<PsiElement> =
    PsiTreeUtil.findChildrenOfType(kt, KtStringTemplateExpression::class.java).filter { text ->
        text.entries.any { it !is KtLiteralStringTemplateEntry } && isMadeOfParts(text.literal())
    }

private fun ParsedSource.drawsUi(): Boolean =
    kt.importDirectives.any { it.importedFqName?.asString().orEmpty().startsWith("androidx.compose.") }

private fun KtCallExpression.formatsInTheSystemLocale(): Boolean {
    val receiver = (parent as? KtDotQualifiedExpression)?.takeIf { it.selectorExpression === this }?.receiverExpression
        ?: return false
    if (NUMBER_FORMATS.matches("${receiver.text}.${name()}")) return valueArguments.isEmpty()
    if (name() != "format") return false
    val format = if (receiver.text == "String") firstArgument() else receiver
    return format is KtStringTemplateExpression && FORMATTED_NUMBER.containsMatchIn(format.literal()) &&
        firstArgument()?.text.orEmpty().contains("locale", ignoreCase = true).not()
}

private fun KtCallExpression.name(): String? = (calleeExpression as? KtNameReferenceExpression)?.getReferencedName()

private fun KtCallExpression.firstArgument(): KtExpression? = valueArguments.firstOrNull()?.getArgumentExpression()

/** What is written in the text itself, without what fills it. */
private fun KtStringTemplateExpression.literal(): String =
    entries.filterIsInstance<KtLiteralStringTemplateEntry>().joinToString("") { it.text }

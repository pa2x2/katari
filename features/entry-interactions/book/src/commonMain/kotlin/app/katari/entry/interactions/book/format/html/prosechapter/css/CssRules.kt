package app.katari.entry.interactions.book.format.html.prosechapter.css

import app.katari.entry.interactions.book.format.html.prosechapter.HtmlProseChapterContract
import org.jsoup.nodes.Element

/** The rules of a set of style sheets, looked up by what an element must have for their selectors to match it. */
internal class CssRules private constructor(rules: List<CssRule>) {
    private val byPseudoElement: Map<CssPseudoElement?, Index> =
        rules.groupBy { it.selector.pseudoElement }.mapValues { (_, rules) -> Index(rules) }

    fun style(pseudoElement: CssPseudoElement): Boolean = pseudoElement in byPseudoElement

    /** What the rules declare on [element], or on its [pseudoElement], in the order they override one another. */
    fun matching(element: Element, pseudoElement: CssPseudoElement? = null): List<CssDeclaration> =
        byPseudoElement[pseudoElement]?.matching(element).orEmpty()

    private class Index(rules: List<CssRule>) {
        private val byId = mutableMapOf<String, MutableList<CssRule>>()
        private val byClass = mutableMapOf<String, MutableList<CssRule>>()
        private val byTag = mutableMapOf<String, MutableList<CssRule>>()
        private val universal = mutableListOf<CssRule>()

        init {
            rules.forEach { rule ->
                val subject = rule.selector.subject
                val group = when {
                    subject.id != null -> byId.getOrPut(subject.id) { mutableListOf() }
                    subject.classes.isNotEmpty() -> byClass.getOrPut(subject.classes.first()) { mutableListOf() }
                    subject.tag != null -> byTag.getOrPut(subject.tag) { mutableListOf() }
                    else -> universal
                }
                group += rule
            }
        }

        fun matching(element: Element): List<CssDeclaration> = buildList {
            element.id().takeIf(String::isNotEmpty)?.let { addAll(byId[it].orEmpty()) }
            element.classNames().forEach { addAll(byClass[it].orEmpty()) }
            addAll(byTag[element.normalName()].orEmpty())
            addAll(universal)
        }
            .filter { it.selector.matches(element) }
            .sortedWith(compareBy({ it.selector.specificity }, CssRule::order))
            .flatMap(CssRule::declarations)
    }

    private class CssRule(val selector: CssSelector, val declarations: List<CssDeclaration>, val order: Int)

    companion object {
        /** Parses groups of style sheets, later ones winning ties, each with a rule budget of its own. */
        fun parse(groups: List<List<String>>, viewport: CssViewport): CssRules = CssRules(
            groups.fold(emptyList()) { rules, sheets -> rules + parseGroup(sheets, viewport, firstOrder = rules.size) },
        )

        private fun parseGroup(sheets: List<String>, viewport: CssViewport, firstOrder: Int): List<CssRule> {
            val rules = mutableListOf<CssRule>()
            sheets.asSequence().flatMap(CssStyleSheetParser::parse).forEach { parsed ->
                if (parsed.media.isNotEmpty() && parsed.media.none { it.matches(viewport) }) return@forEach
                val declarations = CssDeclarations.parse(parsed.declarations)
                if (declarations.isEmpty()) return@forEach
                parsed.selectors.splitTopLevel(',').forEach { raw ->
                    if (rules.size == HtmlProseChapterContract.MAX_CSS_RULES) return rules
                    val selector = CssSelector.parse(raw) ?: return@forEach
                    rules += CssRule(selector, declarations, firstOrder + rules.size)
                }
            }
            return rules
        }
    }
}

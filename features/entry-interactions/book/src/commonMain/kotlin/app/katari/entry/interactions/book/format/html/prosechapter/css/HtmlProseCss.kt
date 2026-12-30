package app.katari.entry.interactions.book.format.html.prosechapter.css

import app.katari.entry.interactions.book.format.html.prosechapter.HtmlProseChapterContract
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.util.IdentityHashMap

internal const val DOCUMENT_STYLE_ATTRIBUTE_PREFIX = "data-katari-style-"

/**
 * The cascade over a chapter's style sheets: which declarations win on each element, by `!important`, origin (browser,
 * presentational attribute, style sheet or `style` attribute), specificity and order, with custom properties inherited
 * and `var()` resolved. Each element gets its winning longhands, computed as [computed] describes, as
 * [DOCUMENT_STYLE_ATTRIBUTE_PREFIX] attributes, which the document parser reads; inheritance of ordinary properties is
 * the parser's job.
 *
 * Styles are computed parents first and kept for the cascade's lifetime, so one instance serves one document.
 */
internal class HtmlProseCss private constructor(
    private val rules: CssRules,
    private val viewport: CssViewport,
) {
    private val styles = IdentityHashMap<Element, ElementStyle>()
    private var rootFontSizeEm = 1f

    fun applyTo(element: Element) = element.setStyle(style(element).longhands)

    /** Gives [target], which stands for the [pseudo] part of [element], the styles of that part; false without any. */
    fun applyTo(target: Element, element: Element, pseudo: CssPseudoElement): Boolean {
        val browser = BROWSER_RULES.matching(element, pseudo)
        val book = rules.matching(element, pseudo)
        if (browser.isEmpty() && book.isEmpty()) return false
        target.setStyle(cascade(style(element), browser, book).longhands)
        return true
    }

    /** Whether any rule styles the [pseudo] part of some element. */
    fun styles(pseudo: CssPseudoElement): Boolean = BROWSER_RULES.style(pseudo) || rules.style(pseudo)

    private fun Element.setStyle(longhands: Map<String, String>) = longhands.forEach { (property, value) ->
        attr("$DOCUMENT_STYLE_ATTRIBUTE_PREFIX$property", value)
    }

    // Ancestors outside the visited subtree, such as <html> for :root variables, are computed on the way.
    private fun style(element: Element): ElementStyle = styles[element] ?: run {
        val parent = element.parent()?.takeUnless { it is Document }?.let(::style)
        val inline = element.attr("style").takeIf(String::isNotBlank)?.let(CssDeclarations::parse).orEmpty()
        val browser = BROWSER_RULES.matching(element) + element.presentationalHints()
        cascade(parent, browser, rules.matching(element) + inline).also { style ->
            if (parent == null) rootFontSizeEm = style.fontSizeEm
            styles[element] = style
        }
    }

    /** [browser] and [book] come in the order they override one another. */
    private fun cascade(
        parent: ElementStyle?,
        browser: List<CssDeclaration>,
        book: List<CssDeclaration>,
    ): ElementStyle {
        val ordered = book.sortedBy { if (it.important) 1 else 0 } // stable: keeps the order within each level
        val ownCustom = ordered.filter { it.property.startsWith("--") }
        val custom = if (ownCustom.isEmpty()) {
            parent?.custom.orEmpty()
        } else {
            LinkedHashMap(parent?.custom.orEmpty()).apply {
                ownCustom.forEach { put(it.property, it.value) }
                replaceAll { _, value -> resolveVariables(value, this, depth = 0) ?: "" }
            }
        }

        val longhands = LinkedHashMap<String, String>()
        var browserLonghands = emptyMap<String, String>()
        fun declare(declaration: CssDeclaration) {
            if (declaration.property.startsWith("--")) return
            val value = resolveVariables(declaration.value, custom, depth = 0) ?: return
            CssShorthands.expand(declaration.property, value).forEach { (longhand, longhandValue) ->
                val replacement = when (longhandValue.trim().lowercase()) {
                    "inherit" -> parent?.longhands?.get(longhand)
                    "revert", "revert-layer" -> browserLonghands[longhand]
                    "initial", "unset" -> null
                    else -> if (isValidCssValue(longhand, longhandValue)) longhandValue else return@forEach
                }
                if (replacement != null) longhands[longhand] = replacement else longhands.remove(longhand)
            }
        }
        browser.forEach(::declare)
        browserLonghands = longhands.toMap()
        ordered.forEach(::declare)

        val parentFontSizeEm = parent?.fontSizeEm ?: 1f
        val fontSizeEm = longhands["font-size"]
            ?.let { fontSizeEm(it, parentFontSizeEm, rootFontSizeEm, viewport) }
            ?: parentFontSizeEm
        // Nothing is measured against text without a size, which only hides the text itself
        val basis = CssLengthBasis(viewport, fontSizeEm.takeIf { it > 0f } ?: 1f, rootFontSizeEm)
        return ElementStyle(custom, longhands.computed(basis), fontSizeEm)
    }

    // A var() that can't resolve makes the whole declaration invalid, as if it weren't there.
    private fun resolveVariables(value: String, custom: Map<String, String>, depth: Int): String? {
        if (!value.contains("var(", ignoreCase = true)) return value
        if (depth > MAX_VARIABLE_DEPTH) return null
        val output = StringBuilder()
        var index = 0
        while (index < value.length) {
            val start = value.indexOf("var(", index, ignoreCase = true)
            if (start < 0) {
                output.append(value, index, value.length)
                break
            }
            output.append(value, index, start)
            var depthCount = 1
            var end = start + 4
            while (end < value.length && depthCount > 0) {
                when (value[end]) {
                    '(' -> depthCount++
                    ')' -> depthCount--
                }
                end++
            }
            if (depthCount != 0) return null
            val inner = value.substring(start + 4, end - 1)
            val name = inner.substringBefore(',').trim()
            val fallback = if (',' in inner) inner.substringAfter(',').trim() else null
            val replacement = custom[name]?.takeIf(String::isNotEmpty)
                ?: fallback?.let { resolveVariables(it, custom, depth + 1) }
                ?: return null
            output.append(resolveVariables(replacement, custom, depth + 1) ?: return null)
            index = end
        }
        return output.toString()
    }

    private class ElementStyle(
        val custom: Map<String, String>,
        val longhands: Map<String, String>,
        val fontSizeEm: Float,
    )

    companion object {
        /**
         * Parses [bookStyleSheets] and then the document's [styleSheets], so the document wins ties. Each group has
         * its own rule budget, so a book-wide sheet can't use up the room of a chapter's own styles.
         */
        fun parse(
            styleSheets: List<String>,
            viewport: CssViewport,
            bookStyleSheets: List<String> = emptyList(),
        ) = HtmlProseCss(CssRules.parse(listOf(bookStyleSheets, styleSheets), viewport), viewport)

        private const val MAX_VARIABLE_DEPTH = 16
    }
}

private val BROWSER_RULES by lazy {
    CssRules.parse(listOf(listOf(BROWSER_STYLES)), CssViewport(widthPx = 0f, heightPx = 0f))
}

package app.katari.entry.interactions.book.format.html.prosechapter.parsing

import app.katari.entry.interactions.book.document.model.BookDocument
import app.katari.entry.interactions.book.document.model.BookDocumentBlock
import app.katari.entry.interactions.book.document.model.BookDocumentBlockContent
import app.katari.entry.interactions.book.document.model.BookDocumentBlockId
import app.katari.entry.interactions.book.document.model.BookDocumentBlockRole
import app.katari.entry.interactions.book.document.model.BookDocumentBox
import app.katari.entry.interactions.book.document.model.BookDocumentBoxStyle
import app.katari.entry.interactions.book.document.model.BookDocumentContent
import app.katari.entry.interactions.book.document.model.BookDocumentFlowStyle
import app.katari.entry.interactions.book.document.model.BookDocumentFontFamily
import app.katari.entry.interactions.book.document.model.BookDocumentPosition
import app.katari.entry.interactions.book.document.model.BookDocumentStyle
import app.katari.entry.interactions.book.format.html.prosechapter.HtmlProseChapterContract
import app.katari.entry.interactions.book.format.html.prosechapter.HtmlProseLimitExceededException
import app.katari.entry.interactions.book.format.html.prosechapter.style.declaredWritingMode
import org.jsoup.nodes.Element
import java.security.MessageDigest

internal class HtmlProseDocumentParser {
    /**
     * [language] is the publication's language, if it declares one, for text that declares none of its own: text is
     * laid out by its language, which decides where words may be hyphenated and which forms of shared characters are
     * drawn.
     */
    fun parse(resourceId: String, revision: String?, body: Element, language: String? = null): BookDocument {
        val context = HtmlProseParsingContext()
        val parsed = mutableListOf<HtmlProseParsedBlock>()
        val publicationStyle = BookDocumentStyle(flow = BookDocumentFlowStyle(languageTag = language))
        HtmlProseBlockParser(context).collectChildren(body, publicationStyle, false, parsed)
        val content = assembleContent(parsed)
        if (content.text.length > HtmlProseChapterContract.MAX_CANONICAL_UTF16) {
            throw HtmlProseLimitExceededException("Canonical chapter text exceeds its UTF-16 limit")
        }
        return BookDocument(resourceId, revision, content, writingMode = body.declaredWritingMode())
    }
}

internal class HtmlProseParsingContext {
    private var semanticUnits = 0
    private var canonicalUtf16 = 0

    fun claimSemanticUnit() {
        semanticUnits += 1
        if (semanticUnits > HtmlProseChapterContract.MAX_BLOCKS) {
            throw HtmlProseLimitExceededException("HTML contains too many semantic blocks")
        }
    }

    fun claimCanonicalText(length: Int) {
        canonicalUtf16 += length
        if (canonicalUtf16 > HtmlProseChapterContract.MAX_CANONICAL_UTF16) {
            throw HtmlProseLimitExceededException("Canonical chapter text exceeds its UTF-16 limit")
        }
    }
}

internal data class HtmlProseParsedBlock(
    val text: String,
    val plainText: String,
    val role: BookDocumentBlockRole,
    val content: BookDocumentBlockContent,
    val style: BookDocumentStyle,
    val explicitId: String?,
    val fragments: List<String>,
    val anchors: Map<String, Int>,
    val boxes: List<HtmlProseParsedBox> = emptyList(),
)

/**
 * The box of one element while its blocks are collected. Compared by identity: each block lists the boxes around
 * it, outermost first, and a box's range is the run of blocks that list it.
 */
internal class HtmlProseParsedBox(val style: BookDocumentBoxStyle)

internal fun assembleContent(parsedBlocks: List<HtmlProseParsedBlock>): BookDocumentContent {
    require(parsedBlocks.isNotEmpty()) { "The prose chapter contains no readable document blocks" }
    val text = StringBuilder()
    val blocks = mutableListOf<BookDocumentBlock>()
    val anchors = linkedMapOf<String, BookDocumentPosition>()
    val usedIds = mutableMapOf<String, Int>()
    val usedFragments = mutableSetOf<String>()
    val boxRanges = linkedMapOf<HtmlProseParsedBox, IntRange>()

    parsedBlocks.forEach { parsed ->
        if (parsed.text.isEmpty()) return@forEach
        parsed.boxes.forEach { box ->
            boxRanges[box] = (boxRanges[box]?.first ?: blocks.size)..blocks.size
        }
        val start = text.length
        text.append(parsed.text)
        val blockId = uniqueBlockId(parsed.explicitId, parsed.role, parsed.plainText, usedIds)
        val sourceFragments = parsed.fragments.filter(usedFragments::add)
        blocks += BookDocumentBlock(
            id = blockId,
            role = parsed.role,
            content = parsed.content,
            plainText = parsed.plainText.trim(),
            sourceFragments = sourceFragments,
            style = parsed.style,
            logicalStart = start,
            logicalEndExclusive = text.length,
        )
        sourceFragments.forEach { fragment ->
            anchors.putIfAbsent(
                fragment,
                BookDocumentPosition(blockId, parsed.anchors[fragment]?.coerceIn(0, parsed.text.length) ?: 0),
            )
        }
    }
    require(blocks.isNotEmpty()) { "The prose chapter contains no readable document blocks" }
    return BookDocumentContent(
        text = text.toString(),
        blocks = blocks,
        anchors = anchors,
        resourceIds = blocks.flatMapTo(linkedSetOf(), BookDocumentBlock::referencedResources),
        boxes = boxRanges.entries
            .sortedWith(
                compareBy<Map.Entry<HtmlProseParsedBox, IntRange>> {
                    it.value.first
                }.thenByDescending { it.value.last },
            )
            .map { (box, range) -> BookDocumentBox(range.first, range.last, box.style) },
    )
}

private fun uniqueBlockId(
    explicitId: String?,
    role: BookDocumentBlockRole,
    text: String,
    usedIds: MutableMap<String, Int>,
): BookDocumentBlockId {
    val base = explicitId?.trim()?.takeIf(String::isNotEmpty)?.take(256) ?: run {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("${role.kind}:${role.level}:${role.depth}:$text".toByteArray())
            .take(8)
            .joinToString("") { byte -> (byte.toInt() and 0xFF).toString(16).padStart(2, '0') }
        "${role.kind.name.lowercase()}-$digest"
    }
    val occurrence = usedIds.getOrDefault(base, 0)
    usedIds[base] = occurrence + 1
    return BookDocumentBlockId(if (occurrence == 0) base else "$base-${occurrence + 1}")
}

private fun BookDocumentBlock.referencedResources(): Set<String> = buildSet {
    (style.fontFamily as? BookDocumentFontFamily.Resource)?.resourceId?.let(::add)
    inlineStyles.mapNotNullTo(this) { range ->
        (range.style.fontFamily as? BookDocumentFontFamily.Resource)?.resourceId
    }
    when (val value = content) {
        is BookDocumentBlockContent.Figure -> add(value.image.resourceId)
        is BookDocumentBlockContent.Disclosure -> addAll(value.body.resourceIds)
        is BookDocumentBlockContent.SideBySide -> value.items.forEach { addAll(it.body.resourceIds) }
        else -> Unit
    }
}

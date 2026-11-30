package app.katari.sync.server.web.page

import kotlinx.html.HTMLTag
import kotlinx.html.SVG
import kotlinx.html.visit

/**
 * An SVG shape, which kotlinx.html has no builder for. Closed with an end tag: HTML parses SVG as foreign content,
 * where a start tag without `/>` or an end tag stays open and would take the next shape inside it, unseen.
 */
internal fun SVG.shape(name: String, vararg attributes: Pair<String, String>) =
    HTMLTag(name, consumer, attributes.toMap(), namespace = null, inlineTag = false, emptyTag = false).visit {}

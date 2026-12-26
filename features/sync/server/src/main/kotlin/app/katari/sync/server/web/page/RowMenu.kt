package app.katari.sync.server.web.page

import kotlinx.html.FlowContent
import kotlinx.html.details
import kotlinx.html.div
import kotlinx.html.span
import kotlinx.html.summary

/**
 * A menu of [items] under a ⋮ button, which [label] names for screen readers. It is a `<details>`, so it opens without
 * the script, which only closes it on a click elsewhere or Escape.
 */
internal fun FlowContent.rowMenu(label: String, items: FlowContent.() -> Unit) {
    details("menu-of row-menu") {
        summary("more-button") {
            attributes["title"] = "More"
            span("hidden-label") { +label }
        }
        div("menu") { items() }
    }
}

package app.katari.sync.server.web.page

import kotlinx.html.FlowContent
import kotlinx.html.b
import kotlinx.html.div
import kotlinx.html.p

/** A row of a settings card: what it is, what it does, and its control. */
internal fun FlowContent.setting(title: String, description: String, control: FlowContent.() -> Unit) {
    div("setting") {
        div("setting-text") {
            b { +title }
            p("sub") { +description }
        }
        div("setting-control") { control() }
    }
}

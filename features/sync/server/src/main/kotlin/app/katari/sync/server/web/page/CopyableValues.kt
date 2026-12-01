package app.katari.sync.server.web.page

import kotlinx.html.ButtonType
import kotlinx.html.FlowContent
import kotlinx.html.button
import kotlinx.html.code
import kotlinx.html.div
import kotlinx.html.id
import kotlinx.html.role
import kotlinx.html.span

/** A value to give someone, such as a one-time code or password, with a copy button the script reveals. */
internal fun FlowContent.copyableValue(value: String, large: Boolean = false) {
    div("value") {
        code(if (large) "large" else null) { +value }
        copyButton("Copy", text = value)
    }
}

/** A button that copies [text], which the script reveals and runs. */
internal fun FlowContent.copyButton(label: String, text: String, classes: String = "bt t") {
    button(type = ButtonType.button, classes = classes) {
        attributes["data-copy"] = text
        attributes["hidden"] = "hidden"
        +label
    }
}

/** Where the script says whether a copy button copied; read out by screen readers as it changes. */
internal fun FlowContent.copyStatus() {
    span("copy-status") {
        id = "copy-status"
        role = "status"
    }
}

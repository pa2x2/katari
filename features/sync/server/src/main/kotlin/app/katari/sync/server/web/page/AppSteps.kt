package app.katari.sync.server.web.page

import kotlinx.html.FlowContent
import kotlinx.html.b

/**
 * Steps in Katari as the pages word them, naming the app's screens and buttons by their labels, so the pages change
 * with those labels.
 */
internal fun FlowContent.inKatariOpen(path: String) {
    +"In Katari, open "
    b { +path }
}

internal fun FlowContent.choose(label: String) {
    +"Choose "
    b { +label }
}

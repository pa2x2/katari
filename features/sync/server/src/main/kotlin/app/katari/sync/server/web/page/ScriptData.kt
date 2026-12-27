package app.katari.sync.server.web.page

import app.katari.sync.server.web.request.WebJson
import kotlinx.html.FlowContent
import kotlinx.html.script
import kotlinx.html.unsafe
import kotlinx.serialization.encodeToString

/** The [data] the page's script starts from, which it finds by [id]. */
internal inline fun <reified T> FlowContent.scriptData(id: String, data: T) {
    script(type = "application/json") {
        attributes["id"] = id
        // So no name in it can end the script
        unsafe { +WebJson.encodeToString(data).replace("<", "\\u003c") }
    }
}

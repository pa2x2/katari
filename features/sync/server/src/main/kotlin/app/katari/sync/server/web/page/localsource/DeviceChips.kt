package app.katari.sync.server.web.page.localsource

import app.katari.sync.server.localtitle.ListedLocalTitle
import kotlinx.html.FlowContent
import kotlinx.html.InputType
import kotlinx.html.div
import kotlinx.html.h2
import kotlinx.html.id
import kotlinx.html.input
import kotlinx.html.label
import kotlinx.html.section
import kotlinx.html.span

/** The [devices] whose library new titles join, and where they join it (`library.js`). */
internal fun FlowContent.libraryCard(devices: List<LocalSourceDevice>, isHidden: Boolean = false) {
    section("card library") {
        id = "library"
        this.isHidden = isHidden
        h2 { +"Add to library on" }
        libraryChoice(devices)
    }
}

/** What [libraryCard] asks. There is one on a page. */
internal fun FlowContent.libraryChoice(devices: List<LocalSourceDevice>) {
    div {
        id = "library-devices"
        deviceChips(devices, title = null)
    }
    div { id = "library-place" }
}

/** A chip per device, chosen where [title] is in its library, or joins it; null for titles that are still added. */
internal fun FlowContent.deviceChips(devices: List<LocalSourceDevice>, title: ListedLocalTitle?) {
    div("choices devices") {
        devices.forEach { device ->
            val description = device.linked.description
            val icon = if (description.platform == "Android") "phone" else "computer"
            if (!device.takesTitles) {
                span("choice device off") {
                    icon(icon)
                    +"${description.name}: Local source is off there"
                }
                return@forEach
            }
            val takesByItself = device.takesByItself(title)
            label("choice device") {
                if (takesByItself) attributes["title"] = "Adds every title by itself"
                input(InputType.checkBox, classes = "visually-hidden") {
                    attributes["autocomplete"] = "off"
                    attributes["data-device"] = device.linked.id.value.toString()
                    attributes["data-name"] = description.name
                    if (device.linked.connected) attributes["data-connected"] = ""
                    checked = device.hasInLibrary(title)
                    disabled = takesByItself
                }
                icon(icon)
                +description.name
            }
        }
    }
}

package app.katari.sync.server.web.page.localsource.editor

import app.katari.sync.server.localtitle.StoredLocalTitle
import app.katari.sync.server.web.page.lastSync
import app.katari.sync.server.web.page.localsource.LocalSourceDevice
import kotlinx.html.FlowContent
import kotlinx.html.InputType
import kotlinx.html.UL
import kotlinx.html.b
import kotlinx.html.div
import kotlinx.html.h2
import kotlinx.html.id
import kotlinx.html.input
import kotlinx.html.label
import kotlinx.html.li
import kotlinx.html.p
import kotlinx.html.section
import kotlinx.html.span
import kotlinx.html.ul

/**
 * Which [devices] have [title] in their library, null for a new one, each with a switch that adds it there or takes it
 * out, and where it is added (`library.js`).
 */
internal fun FlowContent.libraryCard(devices: List<LocalSourceDevice>, title: StoredLocalTitle?, nowMillis: Long) {
    section("card") {
        id = "library"
        div("card-head") {
            h2 { +(if (title == null) "Add to library on" else "In library on") }
            div {
                id = "library-place"
                isHidden = true
                // As last asked of a device that hasn't added it yet
                title?.requests?.values?.find { it.inLibrary }?.let { asked ->
                    attributes["data-profile"] = asked.profileUuid
                    attributes["data-category"] = asked.categoryKey
                }
                selectField("library-profile", "Profile") {}
                selectField("library-category", "Category") {}
            }
        }
        ul("library-devices") { devices.forEach { deviceRow(it, title, nowMillis) } }
    }
}

private fun UL.deviceRow(device: LocalSourceDevice, title: StoredLocalTitle?, nowMillis: Long) {
    val linked = device.linked
    val isThere = title?.holdings?.get(linked.id)?.inLibrary == true
    li(if (isThere) "there" else null) {
        label {
            icon(if (linked.description.platform == "Android") "phone" else "computer")
            div("device-text") {
                b { +linked.description.name }
                p("sub") {
                    when {
                        !device.takesTitles -> +"Local source is off there"
                        device.takesByItself(title) -> +"Adds every title by itself"
                        else -> {
                            if (!linked.connected) +"Last sync "
                            lastSync(linked, nowMillis)
                            switchedText(linked.connected)
                        }
                    }
                }
            }
            if (device.takesTitles) {
                input(InputType.checkBox, classes = "switch") {
                    attributes["role"] = "switch"
                    attributes["autocomplete"] = "off"
                    attributes["data-device"] = linked.id.value.toString()
                    checked = device.hasInLibrary(title)
                    disabled = device.takesByItself(title)
                }
            }
        }
    }
}

/** What comes of the switch where it isn't as the device has the title, of which the styles show the one that is so. */
private fun FlowContent.switchedText(isConnected: Boolean) {
    if (!isConnected) span("joins") { +". Gets it when it next syncs" }
    span("leaves") {
        +(if (isConnected) ". Its files stay there" else ". Leaves its library when it next syncs, its files stay")
    }
}

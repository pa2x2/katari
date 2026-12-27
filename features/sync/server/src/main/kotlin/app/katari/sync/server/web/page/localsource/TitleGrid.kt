package app.katari.sync.server.web.page.localsource

import app.katari.sync.server.localtitle.ListedLocalTitle
import app.katari.sync.server.web.page.ButtonStyle
import app.katari.sync.server.web.page.LOCAL_SOURCE_PATH
import app.katari.sync.server.web.page.byteSizeText
import app.katari.sync.server.web.page.linkButton
import app.katari.sync.server.web.page.plural
import app.katari.sync.server.web.page.rowMenu
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.html.ButtonType
import kotlinx.html.FlowContent
import kotlinx.html.InputType
import kotlinx.html.UL
import kotlinx.html.a
import kotlinx.html.b
import kotlinx.html.button
import kotlinx.html.div
import kotlinx.html.id
import kotlinx.html.img
import kotlinx.html.input
import kotlinx.html.label
import kotlinx.html.li
import kotlinx.html.option
import kotlinx.html.p
import kotlinx.html.role
import kotlinx.html.select
import kotlinx.html.span
import kotlinx.html.ul

/**
 * The covers of [titles], by name. Its script (`resources/web/titles/main.js`) finds, filters and sorts them, by what
 * each says of itself in its `data-` attributes.
 */
internal fun FlowContent.titleGrid(
    titles: List<ListedLocalTitle>,
    devices: List<LocalSourceDevice>,
    formToken: String,
) {
    val inNoLibrary = titles.filterNot { title -> devices.any { it.takesTitles && it.hasInLibrary(title) } }.toSet()
    if (titles.size > 1) {
        titleTools(
            types = ORDERED_TYPES.filter { type ->
                titles.any { it.type == type }
            },
            hasSomeInNoLibrary = inNoLibrary.isNotEmpty(),
        )
    }
    ul("title-grid") {
        id = "titles"
        titles.forEach {
            titleCell(it, isInNoLibrary = it in inNoLibrary, isSelectable = titles.size > 1, devices, formToken)
        }
    }
    div("card") {
        id = "no-match"
        isHidden = true
        p("sub empty") { +"No titles match." }
        button(type = ButtonType.button, classes = ButtonStyle.Outlined.classes) {
            id = "show-all"
            +"Show all titles"
        }
    }
}

private fun FlowContent.titleTools(types: List<EntryType>, hasSomeInNoLibrary: Boolean) {
    div("title-tools") {
        id = "tools"
        isHidden = true
        label("search") {
            icon("search")
            input(InputType.search) {
                id = "search"
                placeholder = "Search titles"
                attributes["aria-label"] = "Search titles"
                attributes["autocomplete"] = "off"
            }
        }
        if (types.size > 1) {
            div("choices") {
                role = "radiogroup"
                attributes["aria-label"] = "Show"
                choice(InputType.radio, name = "type", value = "", label = "All")
                types.forEach { choice(InputType.radio, name = "type", value = it.name, label = typeName(it)) }
            }
        }
        if (hasSomeInNoLibrary) choice(InputType.checkBox, name = "in-no-library", value = "on", IN_NO_LIBRARY)
        label("choice sort") {
            icon("sort")
            select {
                id = "sort"
                attributes["aria-label"] = "Sort by"
                attributes["autocomplete"] = "off"
                option {
                    value = "name"
                    +"Name"
                }
                option {
                    value = "added"
                    +"Last added"
                }
                option {
                    value = "size"
                    +"Size"
                }
            }
        }
        p("visually-hidden") {
            id = "found"
            role = "status"
        }
    }
}

private fun FlowContent.choice(type: InputType, name: String, value: String, label: String) {
    label("choice") {
        input(type, name = name, classes = "visually-hidden") {
            this.value = value
            // The browser would put back what was chosen before the page was reloaded
            attributes["autocomplete"] = "off"
        }
        +label
    }
}

private fun UL.titleCell(
    title: ListedLocalTitle,
    isInNoLibrary: Boolean,
    isSelectable: Boolean,
    devices: List<LocalSourceDevice>,
    formToken: String,
) {
    li {
        attributes["data-key"] = title.key
        attributes["data-type"] = title.type.name
        attributes["data-added"] = title.addedAt.toString()
        attributes["data-size"] = title.stored.bytes.toString()
        if (isInNoLibrary) attributes["data-in-no-library"] = ""
        titleCover(title)
        if (isInNoLibrary) span("cover-tag") { +IN_NO_LIBRARY }
        b("title-name") { a(href = localTitlePath(title.key)) { +title.name } }
        div("title-about") {
            div {
                p("sub") { +chapterCountText(title.type, title.chapterCount) }
                p("sub size") { +byteSizeText(title.stored.bytes) }
                val waiting = title.fileCount - title.stored.count
                if (waiting > 0) p("sub") { +"${plural(waiting.toLong(), "file")} still on the way" }
            }
            rowMenu("More for ${title.name}") {
                linkButton("Edit", localTitlePath(title.key), ButtonStyle.Text)
                if (isSelectable) {
                    button(type = ButtonType.button, classes = ButtonStyle.Text.classes) {
                        attributes["data-selects"] = title.key
                        +"Select"
                    }
                }
                deleteTitleOpener(title)
            }
        }
        deleteTitleDialog(title, devices, formToken, pagePath = LOCAL_SOURCE_PATH)
    }
}

/** The cover of [title], or its name in the place of one. */
private fun FlowContent.titleCover(title: ListedLocalTitle) {
    span("cover") {
        attributes["aria-hidden"] = "true"
        when (val cover = title.cover) {
            null -> span("no-cover") {
                span { +title.name }
                icon(typeIcon(title.type))
            }
            else -> img(src = localPicturePath(cover.sha256), alt = "") { attributes["loading"] = "lazy" }
        }
    }
}

private const val IN_NO_LIBRARY = "In no library"

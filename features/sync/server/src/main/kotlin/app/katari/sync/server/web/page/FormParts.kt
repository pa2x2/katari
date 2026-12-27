package app.katari.sync.server.web.page

import app.katari.sync.server.web.request.FormTokens
import io.ktor.http.encodeURLParameter
import kotlinx.html.ButtonType
import kotlinx.html.FORM
import kotlinx.html.FlowContent
import kotlinx.html.FormEncType
import kotlinx.html.FormMethod
import kotlinx.html.InputType
import kotlinx.html.a
import kotlinx.html.button
import kotlinx.html.div
import kotlinx.html.form
import kotlinx.html.input

internal enum class ButtonStyle(val classes: String) {
    Filled("bt f"),
    Outlined("bt o"),
    Text("bt t"),
    Danger("bt o danger"),
    DangerText("bt t danger"),
    DangerFilled("bt ef"),
}

/** A form that changes something, carrying the visitor's [token] as every POST must ([FormTokens]). */
internal fun FlowContent.postForm(action: String, token: String, classes: String? = null, content: FORM.() -> Unit) {
    form(action = action, method = FormMethod.post, classes = classes) {
        input(InputType.hidden, name = FormTokens.FIELD) { value = token }
        content()
    }
}

/**
 * A form that uploads a file, which sends the visitor's [token] in its address: the body is the file, read only once
 * the token has been checked ([app.katari.sync.server.web.request.sentFormToken]).
 */
internal fun FlowContent.uploadForm(action: String, token: String, classes: String? = null, content: FORM.() -> Unit) {
    form(
        action = "$action?${FormTokens.FIELD}=${token.encodeURLParameter()}",
        method = FormMethod.post,
        encType = FormEncType.multipartFormData,
        classes = classes,
    ) { content() }
}

/**
 * [accessibleLabel] names the button for screen readers when [label] alone doesn't say what it acts on. [classes] are
 * of what the page does with this one, beside its style's.
 */
internal fun FlowContent.submitButton(
    label: String,
    style: ButtonStyle,
    enabled: Boolean = true,
    accessibleLabel: String? = null,
    classes: String? = null,
) {
    button(type = ButtonType.submit, classes = listOfNotNull(style.classes, classes).joinToString(" ")) {
        disabled = !enabled
        accessibleLabel?.let { attributes["aria-label"] = it }
        +label
    }
}

internal fun FlowContent.linkButton(label: String, href: String, style: ButtonStyle) {
    a(href = href, classes = style.classes) { +label }
}

/** A form's buttons, its main action last. */
internal fun FlowContent.actions(content: FlowContent.() -> Unit) {
    div("actions") { content() }
}

/** The signed-in username, for password managers filling a password field of a form that doesn't ask for it. */
internal fun FlowContent.hiddenUsername(username: String) {
    input(InputType.text, name = "username", classes = "visually-hidden") {
        value = username
        readonly = true
        attributes["tabindex"] = "-1"
        attributes["autocomplete"] = "username"
        attributes["aria-hidden"] = "true"
    }
}

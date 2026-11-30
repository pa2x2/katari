package app.katari.sync.server.web.page

import kotlinx.html.ButtonType
import kotlinx.html.FORM
import kotlinx.html.FlowContent
import kotlinx.html.button
import kotlinx.html.div
import kotlinx.html.h2
import kotlinx.html.id
import kotlinx.html.p

/**
 * A form on a page that failed, which the page shows again with its [error]: the dialog of that [id], or another form
 * of the page that takes one, such as the backup upload.
 */
internal class FailedForm(val id: String, val error: FormError)

/** The button that opens a [confirmDialog]: [accessibleLabel] names what it acts on when [label] alone doesn't. */
internal class DialogOpener(val label: String, val style: ButtonStyle, val accessibleLabel: String? = null)

/**
 * Asks before an action, in a dialog over the page it is on, which [opener] opens. The dialog is a popover, so it needs
 * no script, and Cancel, Escape or a click beside it closes it. When the action failed ([failed] names this dialog's
 * [id]), the page comes back with the dialog shown open and the error in it; Cancel then goes to [pagePath], since only
 * a popover the browser opened can be closed in place.
 *
 * The form posts to [action] with [confirm] as its button; [fields] adds what it asks for, given its error.
 */
internal fun FlowContent.confirmDialog(
    id: String,
    opener: DialogOpener,
    heading: String,
    action: String,
    formToken: String,
    confirm: String,
    confirmStyle: ButtonStyle,
    pagePath: String,
    failed: FailedForm? = null,
    fields: FORM.(FormError?) -> Unit = {},
    lede: FlowContent.() -> Unit,
) {
    val error = failed?.takeIf { it.id == id }?.error
    button(type = ButtonType.button, classes = opener.style.classes) {
        attributes["popovertarget"] = id
        opener.accessibleLabel?.let { attributes["aria-label"] = it }
        +opener.label
    }
    div(if (error != null) "dialog shown" else "dialog") {
        this.id = id
        if (error == null) attributes["popover"] = "auto"
        attributes["role"] = "dialog"
        attributes["aria-labelledby"] = "$id-title"
        h2 {
            this.id = "$id-title"
            +heading
        }
        p("lede") { lede() }
        formError(error)
        postForm(action, formToken) {
            fields(error)
            actions {
                if (error != null) {
                    linkButton("Cancel", pagePath, ButtonStyle.Text)
                } else {
                    button(type = ButtonType.button, classes = ButtonStyle.Text.classes) {
                        attributes["popovertarget"] = id
                        attributes["popovertargetaction"] = "hide"
                        +"Cancel"
                    }
                }
                submitButton(confirm, confirmStyle)
            }
        }
    }
}

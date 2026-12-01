package app.katari.sync.server.web.page

import app.katari.sync.protocol.account.AccountCredentials
import app.katari.sync.server.invite.Invites
import kotlinx.html.FlowContent
import kotlinx.html.INPUT
import kotlinx.html.InputType
import kotlinx.html.id
import kotlinx.html.input
import kotlinx.html.label
import kotlinx.html.p
import kotlinx.html.role

/**
 * What a form says after the server refused it: under [field], the name of the field it is about, or above the form
 * when it is about no one field (a throttle, a wrong username or password, a disabled account).
 */
internal class FormError(val message: String, val field: String? = null)

/**
 * A labelled field. Its [hint], or else the hint of its [rules], shows under it until [error] is about it; then the error shows there instead, the field
 * is marked invalid and takes the focus, so a screen reader reads the label and the error together.
 */
internal fun FlowContent.field(
    label: String,
    name: String,
    autocomplete: String,
    type: InputType = InputType.text,
    value: String? = null,
    code: Boolean = false,
    hint: String? = null,
    error: FormError? = null,
    rules: FieldRules? = null,
    required: Boolean = true,
    // Unique on the page, where two dialogs each ask for a password
    id: String = name,
) {
    val errorText = error?.takeIf { it.field == name }?.message
    val note = errorText ?: hint ?: rules?.hint
    label(if (errorText != null) "lbl invalid" else "lbl") {
        htmlFor = id
        +label
    }
    input(type, name = name, classes = if (code) "in code" else "in") {
        this.id = id
        this.required = required
        attributes["autocomplete"] = autocomplete
        if (code || type == InputType.text) {
            attributes["autocapitalize"] = "none"
            attributes["spellcheck"] = "false"
        }
        value?.let { this.value = it }
        rules?.let { applyRules(it) }
        if (note != null) attributes["aria-describedby"] = "$id-note"
        if (errorText != null) {
            attributes["aria-invalid"] = "true"
            autoFocus = true
        }
    }
    note?.let {
        p(if (errorText != null) "field-error" else "hint") {
            this.id = "$id-note"
            +it
        }
    }
}

/**
 * The account rules a field holds to, which the browser checks before sending ([AccountCredentials], the same the
 * server checks), with the rule as the field's hint.
 */
internal enum class FieldRules(val hint: String) {
    NewUsername(FormMessages.USERNAME_RULE),
    NewPassword(FormMessages.PASSWORD_RULE),
    InviteNote("Shown with the waiting invites, so you can tell them apart."),
}

private fun INPUT.applyRules(rules: FieldRules) {
    when (rules) {
        FieldRules.NewUsername -> {
            attributes["maxlength"] = AccountCredentials.MAX_USERNAME_LENGTH.toString()
            // The same characters as AccountCredentials.isValidUsername: letters, decimal digits, '.', '_' and '-'.
            attributes["pattern"] = """[\p{L}\p{Nd}._\-]+"""
            attributes["title"] = rules.hint
        }
        FieldRules.NewPassword -> {
            attributes["minlength"] = AccountCredentials.MIN_PASSWORD_LENGTH.toString()
            attributes["maxlength"] = AccountCredentials.MAX_PASSWORD_LENGTH.toString()
        }
        FieldRules.InviteNote -> attributes["maxlength"] = Invites.NOTE_MAX_LENGTH.toString()
    }
}

/** A new password and its repeat, named `password` and `repeat` as every route reads them. */
internal fun FlowContent.newPasswordFields(label: String, repeatLabel: String, error: FormError?) {
    field(label, "password", "new-password", InputType.password, error = error, rules = FieldRules.NewPassword)
    field(repeatLabel, "repeat", "new-password", InputType.password, error = error)
}

/** An [error] about the whole form, above it; it takes the focus so a screen reader reads it first. */
internal fun FlowContent.formError(error: FormError?) {
    if (error == null || error.field != null) return
    p("error") {
        role = "alert"
        attributes["tabindex"] = "-1"
        attributes["autofocus"] = "autofocus"
        +error.message
    }
}

package app.katari.extension.compat

import app.katari.core.common.web.ExtensionPage
import app.katari.core.common.web.ExtensionPageArea

/**
 * The app's window as an extension's `android.app.Dialog` over the foreground activity reaches it: the dialog opens as
 * one of the app's own, with what the extension put in it. How it looks is the app's; of what an extension sets on the
 * dialog's window only hiding it reaches it. Called on the dialog's thread, usually the main looper's.
 */
interface ExtensionDialogs {
    /**
     * Shows [dialog] until [ShownDialog.dismiss]. The window calls what the state tells of on a thread of its own, and
     * may still while the dialog is being dismissed.
     */
    fun show(dialog: ExtensionDialogState): ShownDialog
}

interface ShownDialog {
    /** Takes on what the extension changed of the dialog it shows. */
    fun update(dialog: ExtensionDialogState)

    fun dismiss()
}

/**
 * An extension's dialog as it is now.
 *
 * @property cancelable whether the user can close it, and with [canceledOnTouchOutside] also by clicking outside it.
 * @property hidden kept open by its extension without the user seeing it.
 * @property onCloseRequest the user closes the dialog, which stays until its extension dismisses it.
 */
class ExtensionDialogState(
    val title: String?,
    val content: ExtensionDialogContent,
    val cancelable: Boolean,
    val canceledOnTouchOutside: Boolean,
    val hidden: Boolean,
    val onCloseRequest: () -> Unit,
)

sealed interface ExtensionDialogContent {
    /**
     * A web page.
     *
     * @property area the part of the page the extension's views let through, such as a captcha alone; null for the
     * whole page, which then takes the dialog's size.
     * @property onLaidOut the dialog shows the page whole and laid it out at this size in CSS pixels, not the size it
     * had hidden.
     */
    class Page(
        val page: ExtensionPage,
        val area: ExtensionPageArea?,
        val onLaidOut: (width: Int, height: Int) -> Unit,
    ) : ExtensionDialogContent

    /** Something to read or fill in, such as a sign-in, [parts] in the order the extension laid them out. */
    class Form(
        val parts: List<Part>,
        val confirm: Button?,
        val dismiss: Button?,
    ) : ExtensionDialogContent {
        val isEmpty: Boolean get() = parts.isEmpty() && confirm == null && dismiss == null
    }

    sealed interface Part

    class Text(val text: String) : Part

    /**
     * A field to type in.
     *
     * @property key the same for the same field each time the dialog changes.
     * @property inputType what it takes, by Android's `InputType`.
     * @property isSecret whether what is typed is hidden, as a password is.
     * @property textChanges moves whenever the extension changed [text] itself, a typed one it altered included.
     * @property isFocused whether the user types here, or the extension wants them to.
     * @property focusRequest the extension's last request for the user to type here, greater than every earlier one of
     * any field; 0 without one.
     * @property onFocus the user starts typing here, while the window shows the fields' requests up to the one given.
     * @property onTextChange takes every text typed, in order, and ahead of a button pressed after it.
     */
    class Field(
        val key: Any,
        val text: String,
        val textChanges: Int,
        val hint: String?,
        val inputType: Int,
        val isSecret: Boolean,
        val isEnabled: Boolean,
        val isFocused: Boolean,
        val focusRequest: Long,
        val error: String?,
        val onFocus: (shownRequest: Long) -> Unit,
        val onTextChange: (String) -> Unit,
    ) : Part

    class Button(val label: String, val isEnabled: Boolean, val onClick: () -> Unit)
}

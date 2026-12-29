package app.katari.extension.compat

import app.katari.core.common.web.ExtensionPage
import app.katari.core.common.web.ExtensionPageArea

/**
 * The app's window as an extension's `android.app.Dialog` over the foreground activity reaches it: the dialog opens as
 * one of the app's own, with the page of the web view the extension put in it. How it looks is the app's; of what an
 * extension sets on the dialog's window only hiding it reaches it. Called on the dialog's thread, the main looper's.
 */
interface ExtensionDialogs {
    /**
     * Shows [dialog] until [ShownDialog.dismiss]. The window tells [listener], on a thread of its own, what happens to
     * it meanwhile, and may still while it is being dismissed.
     */
    fun show(dialog: ExtensionDialogState, listener: ExtensionDialogListener): ShownDialog
}

interface ExtensionDialogListener {
    /** The user closes the dialog, which stays until its extension dismisses it. */
    fun onCloseRequest()

    /** The dialog shows the page whole and laid it out at [width] by [height] CSS pixels, not the size it had hidden. */
    fun onPageLaidOut(width: Int, height: Int)
}

interface ShownDialog {
    /** Takes on what the extension changed of the dialog it shows. */
    fun update(dialog: ExtensionDialogState)

    fun dismiss()
}

/**
 * An extension's dialog showing [page].
 *
 * @property area the part of the page the extension's views let through, such as a captcha alone; null for the whole
 * page, which then takes the dialog's size.
 * @property cancelable whether the user can close it, and with [canceledOnTouchOutside] also by clicking outside it.
 * @property hidden kept open by its extension without the user seeing it.
 */
data class ExtensionDialogState(
    val page: ExtensionPage,
    val area: ExtensionPageArea?,
    val title: String?,
    val cancelable: Boolean,
    val canceledOnTouchOutside: Boolean,
    val hidden: Boolean,
)

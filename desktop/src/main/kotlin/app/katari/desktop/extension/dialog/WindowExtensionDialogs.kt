package app.katari.desktop.extension.dialog

import app.katari.extension.compat.ExtensionDialogListener
import app.katari.extension.compat.ExtensionDialogState
import app.katari.extension.compat.ExtensionDialogs
import app.katari.extension.compat.ShownDialog
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * The extensions' dialogs the app's window shows ([ExtensionDialogsHost]), in the order they were shown, the last on
 * top, without those an extension keeps hidden. Extensions show and change them on their main looper's thread; the
 * window reads them on its own.
 */
@Inject
@SingleIn(AppScope::class)
class WindowExtensionDialogs : ExtensionDialogs {
    private val shown = MutableStateFlow<List<ExtensionDialog>>(emptyList())

    val dialogs: StateFlow<List<ExtensionDialog>> = shown.asStateFlow()

    override fun show(dialog: ExtensionDialogState, listener: ExtensionDialogListener): ShownDialog =
        Shown(listener).also { it.update(dialog) }

    private inner class Shown(private val listener: ExtensionDialogListener) : ShownDialog {
        @Volatile
        private var dismissed = false

        override fun update(dialog: ExtensionDialogState) {
            val next = ExtensionDialog(key = this, state = dialog, listener = listener)
            shown.update { dialogs ->
                when {
                    dismissed || dialog.hidden -> dialogs.without(this)
                    dialogs.any { it.key === this } -> dialogs.map { if (it.key === this) next else it }
                    else -> dialogs + next
                }
            }
        }

        override fun dismiss() {
            dismissed = true
            shown.update { it.without(this) }
        }
    }

    private fun List<ExtensionDialog>.without(key: Any) = filterNot { it.key === key }
}

/**
 * One extension's dialog on screen, whose [listener] hears what the user does with it. The user can close it only where
 * its [state] is cancelable.
 */
class ExtensionDialog(
    val key: Any,
    val state: ExtensionDialogState,
    val listener: ExtensionDialogListener,
)

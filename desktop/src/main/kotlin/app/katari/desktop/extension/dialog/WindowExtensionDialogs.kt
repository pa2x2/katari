package app.katari.desktop.extension.dialog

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
 * top, without those an extension keeps hidden. Extensions show and change them on a thread of their own; the window
 * reads them on its.
 */
@Inject
@SingleIn(AppScope::class)
class WindowExtensionDialogs : ExtensionDialogs {
    private val shown = MutableStateFlow<List<ExtensionDialog>>(emptyList())

    val dialogs: StateFlow<List<ExtensionDialog>> = shown.asStateFlow()

    override fun show(dialog: ExtensionDialogState): ShownDialog = Shown().also { it.update(dialog) }

    private inner class Shown : ShownDialog {
        @Volatile
        private var dismissed = false

        override fun update(dialog: ExtensionDialogState) {
            val next = ExtensionDialog(key = this, state = dialog)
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

/** One extension's dialog on screen, the same [key] each time its [state] changes. */
class ExtensionDialog(val key: Any, val state: ExtensionDialogState)

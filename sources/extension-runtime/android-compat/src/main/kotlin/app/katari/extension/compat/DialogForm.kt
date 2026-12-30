package app.katari.extension.compat

import android.text.method.PasswordTransformationMethod
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import java.util.concurrent.Executor

/** Reads the views an extension put in a dialog without a web view as the form the app shows for them. */
object DialogForm {
    /**
     * What [content] holds, with the dialog's own [confirm] and [dismiss] buttons, which are among its views too. What
     * the user does with them runs on [dialogThread].
     */
    @JvmStatic
    fun of(
        content: ViewGroup,
        confirm: Button?,
        dismiss: Button?,
        dialogThread: Executor,
    ): ExtensionDialogContent.Form {
        val parts = buildList {
            fun add(view: View) {
                if (view.visibility != View.VISIBLE || view === confirm || view === dismiss) return
                when (view) {
                    is EditText -> add(view.asField(content, dialogThread))
                    is Button -> unsupported("a button among its views")
                    is TextView -> if (view.text.isNotBlank()) add(ExtensionDialogContent.Text(view.text.toString()))
                    is ImageView -> if (view.drawable != null && !view.showsPassword()) unsupported("a picture")
                    is ViewGroup -> for (index in 0..<view.childCount) add(view.getChildAt(index))
                    // A plain one only makes room or draws a line
                    else -> if (view.javaClass != View::class.java) unsupported("a ${view.javaClass.name}")
                }
            }
            add(content)
        }
        return ExtensionDialogContent.Form(parts, confirm?.asButton(dialogThread), dismiss?.asButton(dialogThread))
    }

    /** Whether it is the eye that shows a password, alone with its field; the app's own field has one. */
    private fun ImageView.showsPassword(): Boolean {
        val row = parent as? ViewGroup ?: return false
        val others = (0..<row.childCount).map(row::getChildAt).filter { it !== this }
        return hasOnClickListeners() && (others.singleOrNull() as? EditText)?.isPassword == true
    }

    private val EditText.isPassword: Boolean get() = transformationMethod is PasswordTransformationMethod

    /** Whether the extension asked for the user to type in a field since the request [shown] in the window. */
    private fun ViewGroup.hasNewerFocusRequest(shown: Long): Boolean =
        (findFocus() as? EditText)?.let { it.focusRequest > shown } == true

    private fun EditText.asField(content: ViewGroup, dialogThread: Executor) = ExtensionDialogContent.Field(
        key = this,
        text = text.toString(),
        textChanges = textChanges,
        hint = hint?.toString()?.takeIf(String::isNotBlank),
        inputType = inputType,
        isSecret = isPassword,
        isEnabled = isEnabled,
        isFocused = isFocused,
        focusRequest = focusRequest,
        error = error?.toString(),
        onFocus = { shown -> dialogThread.execute { if (!content.hasNewerFocusRequest(shown)) onFocusedByUser() } },
        onTextChange = { typed -> dialogThread.execute { onTyped(typed) } },
    )

    private fun Button.asButton(dialogThread: Executor) = ExtensionDialogContent.Button(
        label = text.toString(),
        isEnabled = isEnabled,
        onClick = { dialogThread.execute { if (isEnabled) performClick() } },
    )

    private fun unsupported(what: String): Nothing =
        throw UnsupportedOperationException("Desktop shows no dialog with $what")
}

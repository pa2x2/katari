package eu.kanade.tachiyomi.ui.browse.source.preferences

import android.content.Context
import android.text.InputType
import android.text.method.PasswordTransformationMethod
import android.widget.EditText
import androidx.preference.EditTextPreference
import androidx.preference.getOnBindEditTextListener
import eu.kanade.tachiyomi.source.failure.runExtensionCode
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat

/**
 * A text preference's field as its source set it up in `setOnBindEditTextListener`: the listener runs against a detached
 * [EditText], as androidx's dialog would run it, and the result is read back for the app's own field.
 */
data class SourceEditText(val text: String, val hint: String?, val input: SourceEditTextInput)

/** How a text a source asks for wants to be edited, as the source set up an [EditText] for it. */
data class SourceEditTextInput(
    val secret: Boolean,
    val singleLine: Boolean,
    val keyboard: SourceTextKeyboard,
    val capitalization: SourceTextCapitalization,
    val autoCorrect: Boolean,
) {
    companion object {
        /** The input of an [EditText] with [inputType] that is [showingDots] for what is typed. */
        fun of(inputType: Int, showingDots: Boolean): SourceEditTextInput {
            val inputClass = inputType and InputType.TYPE_MASK_CLASS
            val variation = inputType and InputType.TYPE_MASK_VARIATION
            // Android shows a password whose field is made a single line afterwards; the app's own field can show it
            val secret = showingDots || isPassword(inputClass, variation)
            val keyboard = when (inputClass) {
                InputType.TYPE_CLASS_NUMBER -> when {
                    secret -> SourceTextKeyboard.NumberPassword
                    inputType and InputType.TYPE_NUMBER_FLAG_DECIMAL != 0 -> SourceTextKeyboard.Decimal
                    else -> SourceTextKeyboard.Number
                }
                InputType.TYPE_CLASS_PHONE -> SourceTextKeyboard.Phone
                InputType.TYPE_CLASS_TEXT -> when (variation) {
                    InputType.TYPE_TEXT_VARIATION_PASSWORD,
                    InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
                    InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
                    -> SourceTextKeyboard.Password
                    InputType.TYPE_TEXT_VARIATION_URI -> SourceTextKeyboard.Uri
                    InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
                    InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS,
                    -> SourceTextKeyboard.Email
                    else -> SourceTextKeyboard.Text
                }
                else -> SourceTextKeyboard.Text
            }
            val capitalization = when {
                inputType and InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS != 0 -> SourceTextCapitalization.Characters
                inputType and InputType.TYPE_TEXT_FLAG_CAP_WORDS != 0 -> SourceTextCapitalization.Words
                inputType and InputType.TYPE_TEXT_FLAG_CAP_SENTENCES != 0 -> SourceTextCapitalization.Sentences
                else -> SourceTextCapitalization.None
            }
            // A plain EditText is multi-line, as androidx's dialog field is unless the source picks another input type.
            val singleLine = secret ||
                inputClass != InputType.TYPE_CLASS_TEXT ||
                inputType and InputType.TYPE_TEXT_FLAG_MULTI_LINE == 0
            return SourceEditTextInput(
                secret = secret,
                singleLine = singleLine,
                keyboard = keyboard,
                capitalization = capitalization,
                autoCorrect = inputType and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS == 0 && !secret,
            )
        }

        private fun isPassword(inputClass: Int, variation: Int) = when (inputClass) {
            InputType.TYPE_CLASS_TEXT ->
                variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                    variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
            InputType.TYPE_CLASS_NUMBER -> variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
            else -> false
        }
    }
}

/** The keyboard an [InputType] asks for. */
enum class SourceTextKeyboard {
    Text,
    Number,
    Decimal,
    NumberPassword,
    Phone,
    Password,
    Uri,
    Email,
}

enum class SourceTextCapitalization {
    None,
    Characters,
    Words,
    Sentences,
}

internal fun EditTextPreference.sourceEditText(context: Context): SourceEditText {
    val editText = EditText(context)
    val current = text.orEmpty()
    editText.setText(current)
    editText.setSelection(current.length)
    val listener = getOnBindEditTextListener()
    try {
        if (listener != null) runExtensionCode { listener.onBindEditText(editText) }
    } catch (error: Exception) {
        // It only dresses the field up, so the setting can still be edited with what it did until then
        logcat(LogPriority.ERROR, error) { "A source failed to configure the field of $key" }
    }
    return SourceEditText(
        text = editText.text.toString(),
        hint = editText.hint?.toString()?.takeIf { it.isNotBlank() },
        input = SourceEditTextInput.of(
            inputType = editText.inputType,
            showingDots = editText.transformationMethod is PasswordTransformationMethod,
        ),
    )
}

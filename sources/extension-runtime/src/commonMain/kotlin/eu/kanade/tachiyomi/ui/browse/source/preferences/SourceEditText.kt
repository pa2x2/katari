package eu.kanade.tachiyomi.ui.browse.source.preferences

/** A text preference's field as its source set it up. */
data class SourceEditText(val text: String, val hint: String?, val input: SourceEditTextInput)

/** How a text a source asks for wants to be edited. */
data class SourceEditTextInput(
    val secret: Boolean,
    val singleLine: Boolean,
    val keyboard: SourceTextKeyboard,
    val capitalization: SourceTextCapitalization,
    val autoCorrect: Boolean,
)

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

package app.katari.entry.interactions.reader.window

/**
 * Where the desktop book reader leaves for: back to the screen it was opened from, its settings, the text rules, the
 * book's details page, the web view.
 */
interface BookReaderNavigation {
    /** False where the app has no web view; the chapter's menu then leaves it out. */
    val webViewAvailable: Boolean

    fun close()

    fun openReaderSettings()

    fun openTextRules()

    fun openEntry(entryId: Long)

    /** Opens another title, picked at the end of the one shown, in this one's place. */
    fun openRelatedEntry(entryId: Long)

    /** Only called while [webViewAvailable]. */
    fun openWebView(url: String, title: String?, sourceId: Long?)
}

package app.katari.entry.interactions.viewer.window

/**
 * Where a reader or player leaves for: back to the screen it was opened from, and the app's other screens. Its settings
 * and the web view open over it and go back to it; an entry takes its place.
 */
interface ViewerNavigation {
    /** False where the app has no web view; the viewer's menu then leaves it out. */
    val webViewAvailable: Boolean

    fun close()

    /** The settings of [surfaceId], the viewer's own, scrolled to the row titled [highlight] when it is given. */
    fun openSettings(surfaceId: String, highlight: String? = null)

    fun openTextRules()

    fun openExtensions()

    fun openEntry(entryId: Long)

    /** Opens another title, picked at the end of the one shown, in this one's place. */
    fun openRelatedEntry(entryId: Long)

    /** Only called while [webViewAvailable]. */
    fun openWebView(url: String, title: String?, sourceId: Long?)
}

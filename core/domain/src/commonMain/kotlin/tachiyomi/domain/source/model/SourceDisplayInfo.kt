package tachiyomi.domain.source.model

/**
 * What the app shows of a source, installed or not. [name] and [visualName][eu.kanade.tachiyomi.source.visualName] are
 * how it is named to people.
 *
 * @param ownName the name the source gives itself, which sources from several stores can share: for what compares
 * sources rather than shows them, and for a source's row, which names the store on a line of its own.
 */
data class SourceDisplayInfo(
    val id: Long,
    val ownName: String,
    val lang: String,
    val isMissing: Boolean,
    /**
     * False when the source isn't installed and its name was never recorded, so [name] is the ID its extension gives
     * it.
     */
    val hasKnownName: Boolean,
    /** The store the source came from, only while another installed source has the same name; null otherwise. */
    val distinguishingStore: String? = null,
) {
    val name: String
        get() = withStore(ownName)

    /** [text], which names the source, followed by the store that tells it from others of its name. */
    fun withStore(text: String): String = if (distinguishingStore == null) text else "$text · $distinguishingStore"

    /** The source for a row of its own where it may not be installed, such as one a setting was made for. */
    fun toSource(): Source = Source(
        id = id,
        lang = lang,
        name = ownName,
        catalogue = null,
        isStub = isMissing,
    )
}

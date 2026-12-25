package tachiyomi.domain.source.service

/** What the person has to do before a source answers. The app leads there and then repeats what failed. */
sealed interface SourceFix {
    val sourceId: Long

    data class SignIn(
        override val sourceId: Long,
        val sourceName: String,
        val url: String,
    ) : SourceFix

    /** Without [preferenceKeys], which name the settings to fill in, all of the source's settings open. */
    data class Settings(
        override val sourceId: Long,
        /** What the source says about them; null when the app itself points at its settings. */
        val message: String? = null,
        val preferenceKeys: List<String> = emptyList(),
    ) : SourceFix
}

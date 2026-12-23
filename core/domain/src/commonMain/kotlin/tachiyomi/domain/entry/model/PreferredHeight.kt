package tachiyomi.domain.entry.model

/**
 * The height a video is wanted in, met as nearly as what a site offers allows: what the anime player starts at while a
 * title has no quality of its own, or what its episodes are downloaded in.
 */
sealed interface PreferredHeight {
    data object Highest : PreferredHeight

    data object Lowest : PreferredHeight

    /** The exact height, else the highest below it, else the lowest above it. */
    data class Near(val height: Int) : PreferredHeight

    companion object {
        /** What a title is downloaded in until another quality is picked for it. */
        val DownloadDefault = Near(720)

        /** The anime player's preferred quality setting, where 0 asks for the highest. */
        fun ofPlayerSetting(height: Int): PreferredHeight = if (height <= 0) Highest else Near(height)

        fun ofDownloadSetting(value: String): PreferredHeight = when (value) {
            "best" -> Highest
            "data_saving" -> Lowest
            else -> value.removeSuffix("p").toIntOrNull()?.let(::Near) ?: DownloadDefault
        }
    }
}

/**
 * How a title's download quality is stored and synced. Versions that offered three qualities know only their names, and
 * take a height such as "1080p" for "balanced".
 */
val PreferredHeight.downloadSetting: String
    get() = when (this) {
        PreferredHeight.Highest -> "best"
        PreferredHeight.Lowest -> "data_saving"
        PreferredHeight.DownloadDefault -> "balanced"
        is PreferredHeight.Near -> "${height}p"
    }

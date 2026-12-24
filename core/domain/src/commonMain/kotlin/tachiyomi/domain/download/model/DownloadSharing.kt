package tachiyomi.domain.download.model

/**
 * Who else has titles whose downloads are asked about, as far as the person may know. Every profile that has a title
 * uses the same files.
 *
 * @property profiles the names of the other profiles that have one of the titles in their library, without locked ones.
 * @property anyLocked whether another profile is protected by an unlock. Whether that one has the titles is never
 * told, so what is said has to fit both.
 */
data class DownloadSharing(val profiles: List<String>, val anyLocked: Boolean) {
    companion object {
        val None = DownloadSharing(profiles = emptyList(), anyLocked = false)
    }
}

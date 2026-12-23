package tachiyomi.domain.entry.model

data class DownloadPreferences(
    val entryId: Long,
    val dubKey: String?,
    val serverKey: String? = null,
    /** The one stream older versions let a title be downloaded from. A quality picked since takes its place. */
    val streamKey: String?,
    val subtitleKey: String?,
    val audioKey: String? = null,
    val quality: PreferredHeight,
    val updatedAt: Long,
)

package tachiyomi.data.entry

import tachiyomi.domain.entry.model.DownloadPreferences
import tachiyomi.domain.entry.model.PreferredHeight

object DownloadPreferencesMapper {
    fun mapPreferences(
        @Suppress("UNUSED_PARAMETER")
        id: Long,
        entryId: Long,
        dubKey: String?,
        streamKey: String?,
        subtitleKey: String?,
        qualityMode: String,
        updatedAt: Long,
        serverKey: String?,
        audioKey: String?,
    ): DownloadPreferences {
        return DownloadPreferences(
            entryId = entryId,
            dubKey = dubKey,
            serverKey = serverKey,
            streamKey = streamKey,
            subtitleKey = subtitleKey,
            audioKey = audioKey,
            quality = PreferredHeight.ofDownloadSetting(qualityMode),
            updatedAt = updatedAt,
        )
    }
}

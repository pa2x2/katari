package tachiyomi.data.entry

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.entry.model.PreferredHeight
import tachiyomi.domain.entry.model.downloadSetting

class DownloadPreferencesMapperTest {

    @Test
    fun `download qualities keep the strings older versions stored`() {
        val stored = mapOf(
            PreferredHeight.Highest to "best",
            PreferredHeight.Near(720) to "balanced",
            PreferredHeight.Lowest to "data_saving",
            PreferredHeight.Near(1080) to "1080p",
        )

        stored.forEach { (quality, value) ->
            quality.downloadSetting shouldBe value
            DownloadPreferencesMapper.mapPreferences(
                id = 0L,
                entryId = 1L,
                dubKey = null,
                streamKey = null,
                subtitleKey = null,
                qualityMode = value,
                updatedAt = 0L,
                serverKey = null,
                audioKey = null,
            ).quality shouldBe quality
        }
    }
}

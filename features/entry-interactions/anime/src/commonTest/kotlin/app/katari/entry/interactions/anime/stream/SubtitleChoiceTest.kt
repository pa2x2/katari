package app.katari.entry.interactions.anime.stream

import eu.kanade.tachiyomi.source.entry.VideoRequest
import eu.kanade.tachiyomi.source.entry.VideoSubtitle
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class SubtitleChoiceTest {

    @Test
    fun `an episode with two subtitles added in the saved language opens with the one added last`() {
        val source = VideoSubtitle(VideoRequest("https://cdn.example.com/en.vtt"), label = "English", language = "en")
        val first = added(fileId = "1")
        val second = added(fileId = "2")

        automaticSubtitle(subtitlePreferenceKey(second), listOf(source, first, second)) shouldBe second
    }

    private fun added(fileId: String) = VideoSubtitle(
        request = VideoRequest("file:///added/$fileId.srt"),
        label = "English",
        language = "en",
        key = addedSubtitleKey("opensubtitles", fileId),
    )
}

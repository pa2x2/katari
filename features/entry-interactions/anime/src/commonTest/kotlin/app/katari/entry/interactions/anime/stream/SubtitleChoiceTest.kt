package app.katari.entry.interactions.anime.stream

import eu.kanade.tachiyomi.source.entry.VideoRequest
import eu.kanade.tachiyomi.source.entry.VideoSubtitle
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class SubtitleChoiceTest {

    @Test
    fun `an added subtitle picked over a later one in its language stays picked in its episode`() {
        val first = added(fileId = "1")
        val second = added(fileId = "2")

        automaticSubtitle(subtitlePreferenceKey(first), listOf(source("en"), first, second)) shouldBe first
    }

    @Test
    fun `an episode without the subtitle added elsewhere opens with one in its language`() {
        val elsewhere = subtitlePreferenceKey(added(fileId = "9"))
        val first = added(fileId = "1")
        val second = added(fileId = "2")
        val english = source("eng")

        automaticSubtitle(elsewhere, listOf(source("en"), first, second)) shouldBe second
        automaticSubtitle(elsewhere, listOf(source("pt", isDefault = true), english)) shouldBe english
    }

    private fun source(language: String, isDefault: Boolean = false) = VideoSubtitle(
        request = VideoRequest("https://cdn.example.com/$language.vtt"),
        label = language,
        language = language,
        isDefault = isDefault,
    )

    private fun added(fileId: String) = VideoSubtitle(
        request = VideoRequest("file:///added/$fileId.srt"),
        label = "English",
        language = "en",
        key = addedSubtitleKey("opensubtitles", fileId),
    )
}

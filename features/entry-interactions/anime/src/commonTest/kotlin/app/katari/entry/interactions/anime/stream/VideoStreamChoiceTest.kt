package app.katari.entry.interactions.anime.stream

import eu.kanade.tachiyomi.source.entry.VideoRequest
import eu.kanade.tachiyomi.source.entry.VideoStream
import eu.kanade.tachiyomi.source.entry.VideoStreamType
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.entry.model.PreferredHeight

class VideoStreamChoiceTest {

    @Test
    fun `the saved stream beats the source's pick, which beats the preferred height and the transport score`() {
        val hls = stream(key = "auto", type = VideoStreamType.HLS)
        val fullHd = stream(key = "", type = VideoStreamType.PROGRESSIVE, height = 1080)
        val sd = stream(key = "sd", type = VideoStreamType.PROGRESSIVE, label = "480p")
        val streams = listOf(hls, fullHd, sd)

        rankStreams(streams, savedKey = "sd", sourceKey = "auto", PreferredHeight.Highest) shouldBe
            listOf(sd, hls, fullHd)
        rankStreams(streams, savedKey = "gone", sourceKey = "sd", PreferredHeight.Highest).first() shouldBe sd
        rankStreams(streams, savedKey = null, sourceKey = null, PreferredHeight.Near(720)).first() shouldBe sd
        rankStreams(streams, savedKey = null, sourceKey = null, PreferredHeight.Highest).first() shouldBe fullHd
        rankStreams(streams, savedKey = null, sourceKey = null, preferredHeight = null).first() shouldBe hls
    }

    @Test
    fun `a height picked for the title beats a saved stream and a source's pick of another height`() {
        val auto = stream(key = "auto", type = VideoStreamType.HLS)
        val fullHd = stream(key = "1080", type = VideoStreamType.PROGRESSIVE, height = 1080)
        val sd = stream(key = "480", type = VideoStreamType.PROGRESSIVE, height = 480)
        fun first(savedKey: String?, sourceKey: String?, picked: Int) = rankStreams(
            streams = listOf(auto, fullHd, sd),
            savedKey = savedKey,
            sourceKey = sourceKey,
            preferredHeight = PreferredHeight.Highest,
            pickedHeight = PreferredHeight.Near(picked),
        ).first()

        first(savedKey = "1080", sourceKey = "1080", picked = 480) shouldBe sd
        first(savedKey = "480", sourceKey = "1080", picked = 720) shouldBe sd
        // Its variants may have the height, which its listing doesn't tell.
        first(savedKey = "auto", sourceKey = null, picked = 480) shouldBe auto
    }

    private fun stream(key: String, type: VideoStreamType, label: String = "", height: Int? = null) = VideoStream(
        request = VideoRequest("https://cdn.example.com/$key$height.m3u8"),
        label = label,
        type = type,
        key = key,
        height = height,
    )
}

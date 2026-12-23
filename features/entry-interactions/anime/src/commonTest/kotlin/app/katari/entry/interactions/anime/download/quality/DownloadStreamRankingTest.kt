package app.katari.entry.interactions.anime.download.quality

import eu.kanade.tachiyomi.source.entry.VideoRequest
import eu.kanade.tachiyomi.source.entry.VideoStream
import eu.kanade.tachiyomi.source.entry.VideoStreamType
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.entry.model.PreferredHeight

class DownloadStreamRankingTest {

    @Test
    fun `the picked height decides before the kind of file and the source's own pick`() {
        val fullHd = stream("hls-1080", VideoStreamType.HLS, height = 1080)
        val hls = stream("hls-360", VideoStreamType.HLS, height = 360)
        val file = stream("mp4-360", VideoStreamType.PROGRESSIVE, height = 360)
        val streams = listOf(hls, file, fullHd)

        fun first(quality: PreferredHeight) = rankDownloadStreams(streams, sourceKey = "hls-360", quality).first()

        first(PreferredHeight.Near(1080)) shouldBe fullHd
        first(PreferredHeight.Near(720)) shouldBe file
    }

    private fun stream(key: String, type: VideoStreamType, height: Int) = VideoStream(
        request = VideoRequest("https://cdn.example.com/$key"),
        type = type,
        key = key,
        height = height,
    )
}

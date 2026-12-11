package eu.kanade.tachiyomi.ui.video.player.subtitle

import androidx.compose.ui.geometry.Rect
import app.katari.video.engine.spi.player.SubtitleAnchored
import app.katari.video.engine.spi.player.SubtitleCue
import app.katari.video.engine.spi.player.SubtitleLine
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.entry.model.SubtitlePosition

class VideoSubtitlePlacementTest {

    @Test
    fun `cues on screen together stack up from the resting line instead of covering each other`() {
        // Media3's subtitle view drew every unplaced cue at the same spot, so two SubRip lines overlapped; a cue its
        // file places mustn't push the stack either.
        val placed = placeSubtitles(
            cues = listOf(
                SubtitleCue("aaaa"),
                SubtitleCue(
                    "cc",
                    line = SubtitleLine.Share(SubtitleAnchored(0.1f, SubtitleAnchored.Anchor.Start)),
                    position = SubtitleAnchored(0.25f, SubtitleAnchored.Anchor.Start),
                ),
                SubtitleCue("bb"),
                SubtitleCue("dd", line = SubtitleLine.Share(SubtitleAnchored(1f, SubtitleAnchored.Anchor.Start))),
            ),
            layout = LAYOUT,
            boundsWidth = 1000f,
            measure = ::measure,
        )

        placed.cues.map { it.left to it.top } shouldBe listOf(
            // Centred in the picture (100 to 900), its bottom on the resting line at 552, moved down by 10
            475f to 512f,
            // A quarter across the picture and a tenth down it
            300f to 70f,
            // Above the first cue
            485f to 462f,
            // Placed at the picture's bottom edge and moved down, held 8 inside the player
            485f to 542f,
        )
    }

    @Test
    fun `a cue rises above the controls it would run under and no further`() {
        // The skip button sits over the bottom panel's end, so only a cue under it has to clear it too
        val controls = LAYOUT.copy(controls = listOf(PANEL, SKIP))
        val centred = placeSubtitles(listOf(SubtitleCue("aaaa")), controls, boundsWidth = 1000f, measure = ::measure)
        val atEnd = placeSubtitles(
            cues = listOf(SubtitleCue("aaaa")),
            layout = controls.copy(position = SubtitlePosition.BOTTOM_RIGHT),
            boundsWidth = 1000f,
            measure = ::measure,
        )

        // Resting at 512 to 562 without controls: the centred cue clears the panel's top at 540 by 8, the cue at the
        // end the skip button's at 480
        centred.cues.single().top shouldBe 482f
        atEnd.cues.single().top shouldBe 422f
    }

    @Test
    fun `a stack too tall for the room above the controls stays at the bottom`() {
        // Held to the room above the controls, it would go to the player's top under the top bar
        val placed = placeSubtitles(
            cues = listOf(SubtitleCue("aaaa"), SubtitleCue("bbbb")),
            layout = LAYOUT.copy(controls = listOf(Rect(0f, 100f, 1000f, 600f))),
            boundsWidth = 1000f,
            measure = ::measure,
        )

        placed.cues.map { it.top } shouldBe listOf(512f, 462f)
    }

    @Test
    fun `a stack dragged past the player's edge is held as one block`() {
        // Holding each line on its own would pile them on the same spot at the edge
        val placed = placeSubtitles(
            cues = listOf(SubtitleCue("aaaa"), SubtitleCue("bbbbbbbb")),
            layout = LAYOUT.copy(position = SubtitlePosition.TOP_LEFT, shiftX = -200f, shiftY = 600f),
            boundsWidth = 1000f,
            measure = ::measure,
        )

        placed.cues.map { it.left to it.top } shouldBe listOf(
            // Both lines keep the cell's left edge, the block's bottom 8 above the player's
            8f to 542f,
            8f to 492f,
        )
    }

    private fun measure(cue: SubtitleCue, width: Int, fixedWidth: Boolean): FakeText {
        val textWidth = minOf(cue.text.length * 10, width)
        return FakeText(width = if (fixedWidth) width else textWidth, linesWidth = textWidth)
    }

    private class FakeText(override val width: Int, override val linesWidth: Int) : MeasuredSubtitleText {
        override val height: Int = 50
        override val firstLineHeight: Float = 50f
    }

    private companion object {
        // A 4:3 picture fitted in a 1000 by 600 player, text 40 pixels tall (padded by 5 a side), resting 48 from its
        // edges, dragged 10 down
        val LAYOUT = VideoSubtitleLayout(
            playerWidth = 1000f,
            playerHeight = 600f,
            textSizePx = 40f,
            position = SubtitlePosition.BOTTOM_CENTER,
            restTop = 48f,
            restMiddle = 300f,
            restBottom = 552f,
            restLeft = 148f,
            restRight = 852f,
            areaLeft = 100f,
            areaTop = 0f,
            areaWidth = 800f,
            areaHeight = 600f,
            shiftX = 0f,
            shiftY = 10f,
            marginPx = 8f,
            controls = emptyList(),
        )

        // A bottom panel across the player from 540 down, and a skip button over its end
        val PANEL = Rect(0f, 540f, 1000f, 600f)
        val SKIP = Rect(800f, 480f, 990f, 530f)
    }
}

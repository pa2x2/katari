package app.katari.sync.ui.arrival.change.menu

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.use
import app.katari.sync.client.arrival.ArrivedChange
import app.katari.sync.ui.arrival.change.ChangePart
import app.katari.sync.ui.arrival.change.KeyChange
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class MenuChangesRecompositionTest {

    // Changed on other devices recomposes a menu's row as more of its changes arrive. A teller that tried one setting
    // after another and returned at the first match read another setting's values back then, and the screen crashed
    // casting them (the chapter list defaults and the default subtitle look did).
    @Test
    fun `a menu's changes read the same after the list of them recomposes`() {
        val look = listOf(
            change("anime_default_subtitle_text_edge", "OUTLINE"),
            change("anime_default_subtitle_text_size", 0.0704f),
            change("anime_default_subtitle_text_color", 0xFFFFFF99.toInt()),
            change("anime_default_subtitle_position", "BOTTOM_CENTER"),
        )
        val chapterList = listOf(
            change("default_chapter_show_previews", false),
            change("default_chapter_filter_by_read", 2L),
            change("default_chapter_sort_by_source_or_number", 2L),
            change("default_chapter_display_by_name_or_number", 1_048_576L),
        )

        told(look) { defaultSubtitleLookChanges(it) } shouldBe listOf("Text color: Changed", "Size: 100% → 132%")
        told(chapterList) { chapterListDefaultChanges(it) } shouldBe
            listOf(
                "Filter: Filtered to Unread",
                "Display: Source title → Chapter number",
                "Sort: By chapter number → By source",
                "Previews and summaries: Turned off",
            )
    }

    /** What [tell] says of [changes] after composing their first one alone, then all of them, then all in reverse. */
    private fun told(changes: List<KeyChange>, tell: @Composable (List<KeyChange>) -> List<ChangePart>): List<String> {
        val shown = mutableStateOf(changes.take(1))
        var parts = emptyList<ChangePart>()
        ImageComposeScene(width = 1, height = 1) { parts = tell(shown.value) }.use { scene ->
            scene.render()
            shown.value = changes
            scene.render(nanoTime = 1_000_000_000L)
            shown.value = changes.reversed()
            scene.render(nanoTime = 2_000_000_000L)
        }
        return parts.map { "${it.name}: ${it.text}" }
    }

    private fun change(key: String, after: Any) = KeyChange(1, key, ArrivedChange(before = null, after = after))
}

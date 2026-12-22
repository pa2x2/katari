package app.katari.gradle.uikit

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class UiKitStoryRulesTest {

    @Test
    fun `a component a story names but never draws is reported, one drawn by another component is not`() {
        val index = SourceText(UI_KIT_COMPONENT_INDEX, "| Dialogs | `Dialog`, `DialogActions`, `VolumeControl` | |")
        val findings = withKotlinParser { parser ->
            val kit = parser.parse(
                SourceText("Kit.kt", "fun Dialog() { DialogFrame() }\nprivate fun DialogFrame() { DialogActions() }"),
            )
            val story = parser.parse(
                SourceText(
                    "Stories.kt",
                    """
                    import app.katari.presentation.kit.VolumeControl
                    val stories = specimens("dialogs", "Dialogs", "Dialog", "DialogActions", "VolumeControl") {
                        Dialog()
                    }
                    """.trimIndent(),
                ),
            )
            checkUiKitStories(listOf(story), listOf(kit), index)
        }

        assertEquals(listOf(2), findings.filter { it.relativePath == "Stories.kt" }.map { it.lineNumber })
    }
}

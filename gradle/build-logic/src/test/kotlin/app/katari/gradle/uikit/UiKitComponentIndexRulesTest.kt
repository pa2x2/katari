package app.katari.gradle.uikit

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class UiKitComponentIndexRulesTest {

    @Test
    fun `kit composables missing from the index and index names that are not kit composables are reported`() {
        val kit = SourceText(
            "core/presentation-core/src/commonMain/kotlin/app/katari/presentation/kit/surface/Kit.kt",
            """
            /** A card. */
            @Composable
            fun Card(content: @Composable () -> Unit) {}

            @OptIn(
                ExperimentalFoundationApi::class,
            )
            @Composable
            fun Modifier.selectionFill(selected: Boolean): Modifier = this

            @Composable
            expect fun rememberPicker(): Picker

            @Composable
            fun Banner(text: String) {}

            @Composable
            internal fun KitOnly() {}

            @Composable
            inline fun <reified T : Enum<T>> Tabs(tabs: List<T>) {}

            fun notComposable() {}

            interface Scope {
                @Composable
                fun Member()
            }
            """.trimIndent(),
        )
        val index = SourceText(
            UI_KIT_COMPONENT_INDEX,
            """
            | Job | Component | Notes |
            |---|---|---|
            | A card | `Card`, `Modifier.selectionFill` | Not a `Surface` |
            | A picker | `rememberPicker` | |
            | A tile | `RemovedTile` | |
            | Tabs | `Tabs` | |
            """.trimIndent(),
        )

        val findings = withKotlinParser { checkUiKitComponentIndex(listOf(it.parse(kit)), index) }

        assertEquals(
            listOf(kit.relativePath to 15, UI_KIT_COMPONENT_INDEX to 5),
            findings.map { it.relativePath to it.lineNumber },
        )
    }
}

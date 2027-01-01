package app.katari.gradle.uikit

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class UiKitBoundaryCheckTest {

    @Test
    fun `a name only the kit may use is found however it is written`() {
        val findings = check(
            SCREEN,
            """
            import androidx.compose.foundation.clickable as onTap
            import androidx.compose.foundation.lazy.LazyColumn
            import androidx.compose.foundation.lazy.grid.*
            import androidx.compose.material3.Text
            import androidx.compose.ui.window.*
            val a = LazyColumn { }
            val b = Popup(position) { }
            val c = GridCells.Fixed(3)
            val d = androidx.compose.ui.platform.LocalWindowInfo.current
            fun e(cells: GridCells) = Modifier.onTap { }
            """,
        )

        assertEquals(listOf(1, 2, 4, 7, 8, 9), findings)
    }

    @Test
    fun `the kit's own components and other names of a package are not mistaken for the platform's`() {
        val findings = check(
            SCREEN,
            """
            import androidx.compose.foundation.lazy.grid.GridCells
            import androidx.compose.ui.window.*
            import app.katari.presentation.kit.dialog.Dialog
            import app.katari.presentation.kit.pager.VerticalPager
            val a = Dialog(onDismissRequest = close) { VerticalPager(state) { } }
            val b = SimpleGridCells.Fixed(7)
            val c: PopupPositionProvider = provider
            // Popup { }
            val d = "Popup"
            """,
        )

        assertEquals(emptyList<Int>(), findings)
    }

    @Test
    fun `sizes and colours typed into a screen are found, computed ones are not`() {
        val findings = check(
            SCREEN,
            """
            import androidx.compose.ui.graphics.Color
            import androidx.compose.ui.unit.*
            private const val PAD = 12
            val a = 12.dp
            val b = (-4.5f).sp
            val c = PAD.dp
            val d = Dp(8f)
            val e = Color(0xFF4CAF50)
            val f = Color.Red
            val g = (8 * 2).dp
            val zero = 0.dp
            val computed = (width / 2).dp
            val picked = Color(entry.seedColor)
            val none = Color.Transparent
            """,
        )

        assertEquals(listOf(4, 5, 6, 7, 8, 9, 10), findings.sorted())
    }

    @Test
    fun `an animation left to Compose's own spring is found, one that names its motion is not`() {
        val findings = check(
            SCREEN,
            """
            import androidx.compose.animation.*
            import androidx.compose.animation.core.animateFloatAsState
            val a = fadeIn()
            val b = slideInVertically { it }
            val c = expandVertically(expandFrom = Alignment.Top)
            val d by animateFloatAsState(if (on) 1f else 0f, label = "d")
            val e = AnimatedVisibility(visible = on, enter = fadeIn(motion.fade())) { }
            val f = Modifier.animateItem()
            val g = fadeIn(motion.fade()) + slideInVertically(motion.move()) { it }
            val h = expandVertically(expandFrom = Alignment.Top, animationSpec = tween(200))
            val i by animateFloatAsState(if (on) 1f else 0f, motion.fade(), label = "i")
            val j = AnimatedVisibility(on, Modifier, g, k) { }
            """,
        )

        assertEquals(listOf(3, 4, 5, 6, 7, 8), findings)
    }

    @Test
    fun `what a right-to-left language puts in the wrong order is found, what keeps its order is not`() {
        val findings = check(
            SCREEN,
            """
            import androidx.compose.ui.AbsoluteAlignment
            import androidx.compose.ui.text.style.TextAlign
            val a = listOf(title, author).joinToString(" · ")
            val b = "${'$'}{chapter.name} · ${'$'}{pages}"
            val c = NumberFormat.getPercentInstance()
            val d = "%.1f MB".format(size)
            val e = TextAlign.Left
            val f = listOf(title, author).joinToLine()
            val g = "${'$'}{page} / ${'$'}{count}"
            val h = NumberFormat.getPercentInstance(formatLocale())
            val i = "%.1f MB".format(formatLocale(), size)
            val j = bytes.joinToString("") { "%02x".format(it) }
            val k = TextAlign.Start
            """,
        )

        assertEquals(listOf(1, 3, 4, 5, 6, 7), findings.distinct().sorted())
    }

    @Test
    fun `a feature's metrics file holds sizes, and a rendering engine also presses and pages by itself`() {
        val code = """
            import androidx.compose.foundation.clickable
            import androidx.compose.foundation.lazy.LazyColumn
            import androidx.compose.ui.unit.dp
            val a = 12.dp
        """

        assertEquals(listOf(1, 2), check("app-ui/src/commonMain/kotlin/stats/StatisticsMetrics.kt", code))
        val engine = "features/entry-interactions/manga/src/commonMain/kotlin/eu/kanade/tachiyomi/ui/reader/viewer/A.kt"
        assertEquals(listOf(2), check(engine, code))
        assertEquals(
            emptyList<Int>(),
            check("core/presentation-core/src/commonMain/kotlin/app/katari/presentation/kit/A.kt", code),
        )
        assertEquals(emptyList<Int>(), check("app/src/test/java/ScreenTest.kt", code))
    }

    private fun check(path: String, code: String): List<Int> = withKotlinParser { parser ->
        // With no kit beside it, the check also reports the components the gallery's rule names
        checkUiKit(parser, listOf(SourceText(path, code.trimIndent())))
            .filter { it.relativePath == path }
            .mapNotNull { it.lineNumber }
    }

    private companion object {
        const val SCREEN = "app-ui/src/commonMain/kotlin/Screen.kt"
    }
}

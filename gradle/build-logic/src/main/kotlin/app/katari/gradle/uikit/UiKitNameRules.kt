package app.katari.gradle.uikit

import org.jetbrains.kotlin.com.intellij.psi.util.PsiTreeUtil
import org.jetbrains.kotlin.psi.KtImportDirective
import org.jetbrains.kotlin.psi.KtNameReferenceExpression
import org.jetbrains.kotlin.psi.KtPackageDirective

/*
 * What the platform offers and only the kit may use, because it has to behave the same everywhere or change with the
 * window or input device. The kit's own colours, shapes and Material components need no rule: they aren't visible
 * outside it. A name joins the list when the kit has something to use instead, which its reason names.
 */
private class KitOnly(val reason: String, val names: Set<String>, val enginesMay: Boolean = false) {
    fun covers(
        name: String,
    ): Boolean = names.any { it == name || (it.endsWith(".*") && name.startsWith(it.dropLast(1))) }
}

private const val COMPOSE = "androidx.compose"
private const val UI_KIT_SKILL = "see .agents/skills/ui-kit"
private const val ADAPTIVE_LAYOUT_SKILL = "see .agents/skills/adaptive-layout"

private val KIT_ONLY = listOf(
    KitOnly(
        "Left and right swap in a language written right to left, so place from start to end. What has sides of " +
            "its own, such as a timeline or a picture, goes in the kit's MediaDirection, and what opens where the " +
            "pointer is takes Modifier.atPoint; $UI_KIT_SKILL",
        setOf(
            "$COMPOSE.foundation.layout.absoluteOffset",
            "$COMPOSE.foundation.layout.absolutePadding",
            "$COMPOSE.foundation.shape.AbsoluteRoundedCornerShape",
            "$COMPOSE.foundation.layout.Arrangement.Absolute",
            "$COMPOSE.ui.AbsoluteAlignment",
            "$COMPOSE.ui.text.style.TextAlign.Left",
            "$COMPOSE.ui.text.style.TextAlign.Right",
        ),
        enginesMay = true,
    ),
    KitOnly(
        "Numbers, dates and names of days are written in formatLocale(), as Arabic countries would get other digits " +
            "than the rest of the app; $UI_KIT_SKILL",
        setOf("$COMPOSE.ui.platform.LocalLocale"),
    ),
    KitOnly(
        "Only presentation-core depends on Compose Material; use the kit component; $UI_KIT_SKILL",
        setOf("$COMPOSE.material.*", "$COMPOSE.material3.*"),
    ),
    KitOnly(
        "Raw dialogs and popups bypass the kit; use the kit's Dialog, Sheet or menu; $UI_KIT_SKILL",
        setOf("$COMPOSE.ui.window.Dialog", "$COMPOSE.ui.window.Popup"),
    ),
    KitOnly(
        "The kit owns pressing: the hand cursor, focus and what is spoken. Use the kit row, button or card for the " +
            "job, or its Modifier.pressable; $UI_KIT_SKILL",
        setOf(
            "$COMPOSE.foundation.clickable",
            "$COMPOSE.foundation.combinedClickable",
            "$COMPOSE.foundation.selection.selectable",
            "$COMPOSE.foundation.selection.toggleable",
        ),
        enginesMay = true,
    ),
    KitOnly(
        "Text is the kit's Text, which takes a role; $UI_KIT_SKILL",
        setOf("$COMPOSE.foundation.text.BasicText"),
        enginesMay = true,
    ),
    KitOnly(
        "Pagers come from app.katari.presentation.kit.pager, which turns one page for a wheel notch or a touchpad " +
            "swipe; $UI_KIT_SKILL",
        setOf("$COMPOSE.foundation.pager.HorizontalPager", "$COMPOSE.foundation.pager.VerticalPager"),
        enginesMay = true,
    ),
    KitOnly(
        "The window's size and posture come from currentWindowLayout(), or a kit layout adapts to them; " +
            ADAPTIVE_LAYOUT_SKILL,
        setOf(
            "$COMPOSE.ui.platform.LocalConfiguration",
            "$COMPOSE.ui.platform.LocalWindowInfo",
            "androidx.window.*",
        ),
    ),
    KitOnly(
        "Compose's own box keeps its old sizes when the density changes while it is open; use " +
            "app.katari.presentation.kit.layout.BoxWithConstraints; $UI_KIT_SKILL",
        setOf("$COMPOSE.foundation.layout.BoxWithConstraints"),
    ),
    KitOnly(
        "A vertical list of rows is the kit's RowList (fastScroll = true for long lists); $ADAPTIVE_LAYOUT_SKILL",
        setOf("$COMPOSE.foundation.lazy.LazyColumn"),
    ),
    KitOnly(
        "A scrolling grid is the kit's CoverGrid, or CardFlow for cards of varying height; $ADAPTIVE_LAYOUT_SKILL",
        setOf(
            "$COMPOSE.foundation.lazy.grid.LazyVerticalGrid",
            "$COMPOSE.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid",
        ),
    ),
    KitOnly(
        "Grid columns come from the kit: coverGridCells for covers, coverListCells for covers one to a line, " +
            "RowGridColumn for entries shown as rows, CardFlow for cards; $ADAPTIVE_LAYOUT_SKILL",
        setOf("grid.GridCells", "staggeredgrid.StaggeredGridCells").flatMapTo(mutableSetOf()) { cells ->
            listOf("Fixed", "Adaptive", "FixedSize").map { "$COMPOSE.foundation.lazy.$cells.$it" }
        },
    ),
)

internal fun checkKitOnlyNames(source: ParsedSource): List<UiKitFinding> {
    val rules = KIT_ONLY.filter { !it.enginesMay || !source.relativePath.isRenderingEngine() }
    val imports = source.kt.importDirectives.flatMap { directive ->
        val name = directive.importedFqName?.asString().orEmpty()
        val imported = if (directive.isAllUnder) "$name.*" else name
        rules.filter { it.covers(imported) }.map { source.finding(directive, it.reason) }
    }
    val importedNames = source.kt.importDirectives.mapNotNull { it.importedFqName?.asString() }.toSet()
    val names = SourceNames(source.kt)
    val uses = PsiTreeUtil.findChildrenOfType(source.kt, KtNameReferenceExpression::class.java)
        .filter {
            PsiTreeUtil.getParentOfType(it, KtImportDirective::class.java, KtPackageDirective::class.java) == null
        }
        .flatMap { reference ->
            // A name imported by itself is reported once, on its import
            val used = names.namesOf(reference) - importedNames
            rules.filter { rule -> used.any(rule::covers) }.map { source.finding(reference, it.reason) }
        }
    return (imports + uses).distinct()
}

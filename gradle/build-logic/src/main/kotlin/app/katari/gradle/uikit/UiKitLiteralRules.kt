package app.katari.gradle.uikit

import org.jetbrains.kotlin.com.intellij.psi.util.PsiTreeUtil
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtBinaryExpression
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtConstantExpression
import org.jetbrains.kotlin.psi.KtDotQualifiedExpression
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtNameReferenceExpression
import org.jetbrains.kotlin.psi.KtParenthesizedExpression
import org.jetbrains.kotlin.psi.KtPrefixExpression
import org.jetbrains.kotlin.psi.KtProperty

/*
 * A size or colour typed into a screen is one the kit's scales don't know, so it neither lines up with the others nor
 * follows the theme. A feature that draws something of its own keeps its sizes together in a file named …Metrics.kt,
 * where they can be read side by side, and rendering engines compute theirs from the content.
 */
private const val SIZES =
    "Sizes come from KatariTheme.spacing and sizes or a kit component's parameters; a feature's own drawing keeps " +
        "its sizes in one …Metrics.kt file; see .agents/skills/ui-kit"
private const val COLOURS =
    "Colours are picked by role: SurfaceContainer for fills, ContentTone for content, KatariTheme.chart for " +
        "drawings; see .agents/skills/ui-kit"

private const val UNIT = "androidx.compose.ui.unit"
private const val COLOR = "androidx.compose.ui.graphics.Color"
private val SIZE_UNITS = setOf("$UNIT.dp", "$UNIT.sp")
private val SIZE_TYPES = setOf("$UNIT.Dp", "$UNIT.TextUnit")

// Neither is a colour someone picked
private val NO_COLORS = setOf("$COLOR.Transparent", "$COLOR.Unspecified", "$COLOR.Companion")

internal fun checkLiterals(source: ParsedSource): List<UiKitFinding> {
    if (source.relativePath.isRenderingEngine()) return emptyList()
    val names = SourceNames(source.kt)
    val constants = PsiTreeUtil.findChildrenOfType(source.kt, KtProperty::class.java)
        .filter { !it.isLocal && !it.isVar }
        .mapNotNull { property -> property.initializer?.let { property.name to it } }
        .toMap()

    fun KtExpression.number(): Double? = when (this) {
        is KtConstantExpression -> text.replace("_", "").trimEnd('f', 'F', 'L').let { digits ->
            digits.toDoubleOrNull() ?: digits.removePrefix("0x").toLongOrNull(radix = 16)?.toDouble()
        }
        is KtParenthesizedExpression -> expression?.number()
        is KtPrefixExpression -> baseExpression?.number()?.takeIf { operationToken == KtTokens.MINUS }
        // Which operation it is doesn't matter: a number made of numbers is typed in, zero only when all of them are
        is KtBinaryExpression -> left?.number()?.let { a -> right?.number()?.let { b -> maxOf(a, b) } }
        is KtNameReferenceExpression ->
            (constants[getReferencedName()] as? KtConstantExpression)?.number()
        else -> null
    }

    fun KtNameReferenceExpression.isOneOf(expected: Set<String>) = names.namesOf(this).any { it in expected }

    val sizes = if (source.relativePath.endsWith("Metrics.kt")) {
        emptyList()
    } else {
        val units = PsiTreeUtil.findChildrenOfType(source.kt, KtDotQualifiedExpression::class.java).filter {
            val unit = it.selectorExpression as? KtNameReferenceExpression
            unit != null && unit.isOneOf(SIZE_UNITS) && it.receiverExpression.isTypedIn { number() }
        }
        units + source.callsWithNumbers { callee, first -> callee.isOneOf(SIZE_TYPES) && first.isTypedIn { number() } }
    }
    val colours = source.callsWithNumbers { callee, first ->
        names.namesOf(callee).any { it == COLOR } && first.number() != null
    } + PsiTreeUtil.findChildrenOfType(source.kt, KtNameReferenceExpression::class.java).filter { reference ->
        names.namesOf(reference).any { it.startsWith("$COLOR.") && it !in NO_COLORS } &&
            reference.parent is KtDotQualifiedExpression
    }
    return sizes.map { source.finding(it, SIZES) } + colours.map { source.finding(it, COLOURS) }
}

private fun KtExpression.isTypedIn(number: KtExpression.() -> Double?): Boolean = (number() ?: 0.0) != 0.0

private fun ParsedSource.callsWithNumbers(
    matches: (callee: KtNameReferenceExpression, first: KtExpression) -> Boolean,
): List<KtExpression> = PsiTreeUtil.findChildrenOfType(kt, KtCallExpression::class.java).filter { call ->
    val callee = call.calleeExpression as? KtNameReferenceExpression
    val first = call.valueArguments.firstOrNull()?.getArgumentExpression()
    callee != null && first != null && matches(callee, first)
}

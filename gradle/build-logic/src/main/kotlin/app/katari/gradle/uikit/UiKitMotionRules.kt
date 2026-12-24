package app.katari.gradle.uikit

import org.jetbrains.kotlin.com.intellij.psi.util.PsiTreeUtil
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtLambdaArgument
import org.jetbrains.kotlin.psi.KtNameReferenceExpression

/*
 * Compose's animations fall back to springs of their own, not the theme's, and nothing about the call shows it: the one
 * bar or row that moves differently from the rest of the app is only noticed beside the others.
 */
private const val MOTION =
    "Compose falls back to a spring of its own here; name one from KatariTheme.motion, or a timing chosen on " +
        "purpose; see .agents/skills/ui-kit"
private const val LIST_ITEMS = "List items move and fade with the kit's itemMotion(); see .agents/skills/ui-kit"

private const val ANIMATION = "androidx.compose.animation"

/** Parameters that fall back to Compose's own motion, each with its place among the arguments. */
private val MOTION_PARAMETERS: Map<String, Map<String, Int>> =
    listOf("fadeIn", "fadeOut", "scaleIn", "scaleOut", "animateContentSize")
        .plus(listOf("slideIn", "slideOut").flatMap { listOf(it, "${it}Vertically", "${it}Horizontally") })
        .plus(listOf("expandIn", "expandVertically", "expandHorizontally"))
        .plus(listOf("shrinkOut", "shrinkVertically", "shrinkHorizontally"))
        .associate { "$ANIMATION.$it" to mapOf("animationSpec" to 0) } +
        listOf("Float", "Dp", "Int", "IntOffset", "IntSize", "Offset", "Size", "Rect")
            .associate { "$ANIMATION.core.animate${it}AsState" to mapOf("animationSpec" to 1) } +
        mapOf(
            "$ANIMATION.animateColorAsState" to mapOf("animationSpec" to 1),
            "$ANIMATION.Crossfade" to mapOf("animationSpec" to 2),
            "$ANIMATION.AnimatedContent" to mapOf("transitionSpec" to 2),
            "$ANIMATION.AnimatedVisibility" to mapOf("enter" to 2, "exit" to 3),
        )

internal fun checkMotion(source: ParsedSource): List<UiKitFinding> {
    val names = SourceNames(source.kt)
    return PsiTreeUtil.findChildrenOfType(source.kt, KtCallExpression::class.java).mapNotNull { call ->
        val callee = call.calleeExpression as? KtNameReferenceExpression ?: return@mapNotNull null
        if (callee.getReferencedName() == "animateItem") return@mapNotNull source.finding(call, LIST_ITEMS)
        val parameters = names.namesOf(callee).firstNotNullOfOrNull(MOTION_PARAMETERS::get)
        source.finding(call, MOTION).takeIf { parameters != null && !call.names(parameters) }
    }
}

private fun KtCallExpression.names(parameters: Map<String, Int>): Boolean {
    val inParentheses = valueArguments.filter { it !is KtLambdaArgument }
    val byName = inParentheses.mapNotNull { it.getArgumentName()?.asName?.asString() }.toSet()
    return parameters.all { (name, place) ->
        name in byName || inParentheses.getOrNull(place)?.isNamed() == false
    }
}

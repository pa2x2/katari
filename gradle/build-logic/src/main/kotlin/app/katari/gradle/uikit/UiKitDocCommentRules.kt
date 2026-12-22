package app.katari.gradle.uikit

import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtNamedFunction

/*
 * Agents find kit components by searching the kit's doc comments for the job they need done: a component whose comment
 * doesn't say its job gets built again under another name somewhere else. So every public top-level composable of
 * app.katari.presentation.kit has a doc comment, one of its overloads at least. Scope members, such as
 * PageSpreadScope.Pages, are found through the component that provides the scope.
 */

internal fun checkUiKitDocComments(components: List<KitComponent>): List<UiKitFinding> = components
    .filterNot { it.documented }
    .map { component ->
        UiKitFinding(
            component.relativePath,
            component.lineNumber,
            "${component.name} has no doc comment; say what job it does and where it is used, which is how the kit's " +
                "components are found",
        )
    }

/** A public kit composable, whatever its overloads, at its first one. */
internal class KitComponent(
    val name: String,
    val relativePath: String,
    val lineNumber: Int,
    val documented: Boolean,
)

internal fun List<ParsedSource>.kitComponents(): List<KitComponent> =
    flatMap { source -> source.publicTopLevelComposables().map { source to it } }
        .groupBy { (_, function) -> function.name.orEmpty() }
        .map { (name, overloads) ->
            val (source, function) = overloads.first()
            KitComponent(
                name = name,
                relativePath = source.relativePath,
                lineNumber = source.lineOf(function.nameIdentifier ?: function),
                documented = overloads.any { (_, overload) -> overload.docComment != null },
            )
        }

private fun ParsedSource.publicTopLevelComposables(): List<KtNamedFunction> = kt.declarations
    .filterIsInstance<KtNamedFunction>()
    .filter { function ->
        function.annotationEntries.any { it.shortName?.asString() == "Composable" } &&
            HIDDEN.none(function::hasModifier)
    }

private val HIDDEN = listOf(KtTokens.PRIVATE_KEYWORD, KtTokens.INTERNAL_KEYWORD)

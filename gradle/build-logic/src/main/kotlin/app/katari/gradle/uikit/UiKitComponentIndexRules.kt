package app.katari.gradle.uikit

import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtNamedFunction

/*
 * Agents find kit components through the index in the ui-kit skill, by the job they do: a component missing from it
 * gets built again under another name somewhere else. So the index must name every public top-level composable of
 * app.katari.presentation.kit, and its Component column may name nothing else, which keeps renamed and deleted components
 * out of it. Scope members, such as PageSpreadScope.Pages, are found through the component that provides the scope.
 */

internal const val UI_KIT_COMPONENT_INDEX = ".agents/skills/ui-kit/components.md"

internal fun checkUiKitComponentIndex(
    kit: List<ParsedSource>,
    index: SourceText?,
): List<UiKitFinding> {
    val kitComposables = kit.flatMap { source -> source.publicTopLevelComposables() }
    if (index == null) {
        return listOf(
            UiKitFinding(
                UI_KIT_COMPONENT_INDEX,
                null,
                "The kit's components index is missing; it lists every public kit composable by the job it does",
            ),
        )
    }
    val indexed = index.indexedComponents()
    val kitNames = kitComposables.map { it.name }.toSet()
    val indexedNames = indexed.map { it.name }.toSet()
    val unindexed = kitComposables
        .filter { it.name !in indexedNames }
        .distinctBy { it.name }
        .map { composable ->
            UiKitFinding(
                composable.relativePath,
                composable.lineNumber,
                "${composable.name} is missing from the kit's components index; add a row for its job to " +
                    UI_KIT_COMPONENT_INDEX,
            )
        }
    val stale = indexed
        .filter { it.name !in kitNames }
        .map { entry ->
            UiKitFinding(
                index.relativePath,
                entry.lineNumber,
                "${entry.name} is not a public kit composable; the index's Component column names only those",
            )
        }
    return unindexed + stale
}

internal class IndexedName(val name: String, val relativePath: String, val lineNumber: Int)

private fun ParsedSource.publicTopLevelComposables(): List<IndexedName> = kt.declarations
    .filterIsInstance<KtNamedFunction>()
    .filter { function ->
        function.annotationEntries.any { it.shortName?.asString() == "Composable" } &&
            HIDDEN.none(function::hasModifier)
    }
    .map { function -> IndexedName(function.name.orEmpty(), relativePath, lineOf(function.nameIdentifier ?: function)) }

internal fun SourceText.indexedComponents(): List<IndexedName> {
    return content.lines().flatMapIndexed { index, line ->
        val cells = line.split("|")
        // A table row is "| Job | Component | Notes |"; its header row names the columns
        if (!line.startsWith("|") || cells.size < 4 || cells[2].trim() == "Component") return@flatMapIndexed emptyList()
        INDEXED_NAME.findAll(cells[2]).map { IndexedName(it.groupValues[1], relativePath, index + 1) }.toList()
    }
}

private val HIDDEN = listOf(KtTokens.PRIVATE_KEYWORD, KtTokens.INTERNAL_KEYWORD)
private val INDEXED_NAME = Regex("""`(?:[\w.]+\.)?(\w+)`""")

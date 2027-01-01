package app.katari.gradle.uikit

import org.jetbrains.kotlin.com.intellij.psi.util.PsiTreeUtil
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtElement
import org.jetbrains.kotlin.psi.KtImportDirective
import org.jetbrains.kotlin.psi.KtNameReferenceExpression
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtStringTemplateExpression

/*
 * The UI kit's gallery is where people and agents look at a component before using or changing it, and where a change
 * to one is checked in every theme and text size. So each of the kit's public composables needs a story there, unless it
 * draws nothing by itself. A story names what it shows in the arguments of its `specimens(…)` or `window(…)`
 * call, after its id and title, and its file has to use what it names, itself or through another kit component, as a
 * dialog's buttons are.
 */

internal const val UI_KIT_STORIES = "tools/ui-kit-gallery/src/main/kotlin/app/katari/tools/uikitgallery/stories/"

internal fun checkUiKitStories(
    stories: List<ParsedSource>,
    kit: List<ParsedSource>,
    components: List<KitComponent>,
): List<UiKitFinding> {
    val named = stories.flatMap { file -> file.namedComponents().map { file to it } }
    val shown = named.map { (_, component) -> component.name }.toSet()
    val untold = components
        .filter { it.name !in shown && it.name !in DRAWS_NOTHING }
        .map { component ->
            UiKitFinding(
                component.relativePath,
                component.lineNumber,
                "${component.name} has no story in the UI kit's gallery; show its states in $UI_KIT_STORIES, or " +
                    "add it to DRAWS_NOTHING in UiKitStoryRules.kt if it draws nothing by itself",
            )
        }
    val drawnBy = kit.flatMap { file -> file.kt.declarations.filterIsInstance<KtNamedFunction>() }
        .groupBy({ it.name.orEmpty() }, { it.usedNames() })
        .mapValues { (_, overloads) -> overloads.flatten().toSet() }
    val used = stories.associateWith { file -> file.kt.usedNames().withWhatTheyDraw(drawnBy) }
    val unused = named
        .filter { (file, component) -> component.name !in used.getValue(file) }
        .map { (_, component) ->
            UiKitFinding(
                component.relativePath,
                component.lineNumber,
                "The story says it shows ${component.name}, but its file never draws it",
            )
        }
    val needless = DRAWS_NOTHING
        .filter { name -> name in shown || components.none { it.name == name } }
        .map { name ->
            UiKitFinding(
                "gradle/build-logic/src/main/kotlin/app/katari/gradle/uikit/UiKitStoryRules.kt",
                null,
                "$name is in DRAWS_NOTHING but has a story or is no longer a public kit composable",
            )
        }
    return untold + unused + needless
}

private class NamedComponent(val name: String, val relativePath: String, val lineNumber: Int)

private fun ParsedSource.namedComponents(): List<NamedComponent> =
    PsiTreeUtil.findChildrenOfType(kt, KtCallExpression::class.java)
        .filter { it.calleeExpression?.text in STORY_CALLS }
        .flatMap { story -> story.valueArguments.drop(ID_AND_TITLE) }
        .mapNotNull { it.getArgumentExpression() as? KtStringTemplateExpression }
        .map { NamedComponent(it.text.trim('"').substringAfterLast('.'), relativePath, lineOf(it)) }

private fun KtElement.usedNames(): Set<String> =
    PsiTreeUtil.findChildrenOfType(this, KtNameReferenceExpression::class.java)
        .filter { PsiTreeUtil.getParentOfType(it, KtImportDirective::class.java) == null }
        .map { it.getReferencedName() }
        .toSet()

private fun Set<String>.withWhatTheyDraw(drawnBy: Map<String, Set<String>>): Set<String> {
    val found = toMutableSet()
    var latest: Set<String> = this
    while (latest.isNotEmpty()) {
        latest = latest.flatMap { drawnBy[it].orEmpty() }.toSet() - found
        found += latest
    }
    return found
}

/** The kit composables that only measure, remember, listen or set up what others draw. */
private val DRAWS_NOTHING = setOf(
    "ReportScreenTitle",
    "HideDocks",
    "HideDocksForSelection",
    "FullWindowContent",
    "ProvideWindowLayout",
    "BoxWithConstraints",
    "MediaDirection",
    "currentWindowLayout",
    "DockedScreen",
    "ProvideTextRole",
    "ProvideWindowHasMouse",
    "KatariTheme",
    "KatariPreviewTheme",
    "EInkScreen",
    "KeyboardFocusHost",
    "rememberViewerBarsFocus",
    "ViewerBarsTabStop",
    "workedByRemote",
    "usesScreenReader",
    "takesOffer",
    "KeyboardShortcutHandler",
    "KeyboardShortcutScope",
    "OneTabStop",
    "moveCursor",
    "dragsWithMouse",
    "pressable",
    "plus",
    "rememberSyncedTextFieldState",
    "showSoftKeyboard",
    "touchpadPinch",
    "viewerSidesPadding",
    "fillArgb",
    "itemMotion",
    "isLight",
    "columnCount",
    "coverShelfWidth",
    "entryCoverScale",
    "label",
    "markdownStyle",
    "rememberCollapsingHeaderState",
    "rememberCoverSizing",
    "rememberDocumentPicker",
    "rememberMotionScope",
    "rememberPageTurnState",
    "rememberScreenPagerState",
    "shape",
)

private val STORY_CALLS = setOf("specimens", "window")
private const val ID_AND_TITLE = 2

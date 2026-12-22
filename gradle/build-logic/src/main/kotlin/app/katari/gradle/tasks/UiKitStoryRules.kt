package app.katari.gradle.tasks

/*
 * The UI kit's gallery is where people and agents look at a component before using or changing it, and where a change
 * to one is checked in every theme and text size. So each composable the components index names needs a story there,
 * unless it draws nothing by itself. A story names what it shows in the arguments of its `specimens(…)` or `window(…)`
 * call, after its id and title.
 */

internal const val UI_KIT_STORIES = "tools/ui-kit-gallery/src/main/kotlin/app/katari/tools/uikitgallery/stories/"

internal fun checkUiKitStories(
    kotlinSources: List<UiKitBoundarySource>,
    index: UiKitBoundarySource?,
): List<UiKitBoundaryFinding> {
    // The index's own rules report a missing one
    val indexed = index?.indexedComponents()?.distinctBy { it.name } ?: return emptyList()
    val shown = kotlinSources
        .filter { it.relativePath.startsWith(UI_KIT_STORIES) }
        .flatMap { it.shownComponents() }
        .toSet()
    val untold = indexed
        .filter { it.name !in shown && it.name !in DRAWS_NOTHING }
        .map { component ->
            UiKitBoundaryFinding(
                component.relativePath,
                component.lineNumber,
                "${component.name} has no story in the UI kit's gallery; show its states in $UI_KIT_STORIES, or " +
                    "add it to DRAWS_NOTHING in UiKitStoryRules.kt if it draws nothing by itself",
            )
        }
    val needless = DRAWS_NOTHING
        .filter { name -> name in shown || indexed.none { it.name == name } }
        .map { name ->
            UiKitBoundaryFinding(
                "gradle/build-logic/src/main/kotlin/app/katari/gradle/tasks/UiKitStoryRules.kt",
                null,
                "$name is in DRAWS_NOTHING but has a story or is no longer in the components index",
            )
        }
    return untold + needless
}

private fun UiKitBoundarySource.shownComponents(): List<String> =
    STORY_ARGUMENTS.findAll(content).flatMap { story ->
        STRING_LITERAL.findAll(story.groupValues[1]).drop(ID_AND_TITLE).map {
            it.groupValues[1].substringAfterLast('.')
        }
    }.toList()

/** The kit composables that only measure, remember, listen or set up what others draw. */
private val DRAWS_NOTHING = setOf(
    "ReportScreenTitle",
    "HideDocks",
    "HideDocksForSelection",
    "FullWindowContent",
    "ProvideWindowLayout",
    "currentWindowLayout",
    "KatariTheme",
    "KatariPreviewTheme",
    "EInkScreen",
    "KeyboardShortcutHandler",
    "KeyboardShortcutScope",
    "clickCursor",
    "moveCursor",
    "dragsWithMouse",
    "touchpadPinch",
    "viewerSidesPadding",
    "fillArgb",
    "isLight",
    "columnCount",
    "coverShelfWidth",
    "entryCoverScale",
    "markdownStyle",
    "rememberCoverSizing",
    "rememberDocumentPicker",
    "rememberMotionScope",
    "rememberPageTurnState",
)

private const val ID_AND_TITLE = 2

// Up to the brace that opens the story's content; no argument holds one
private val STORY_ARGUMENTS = Regex("""\b(?:specimens|window)\(([^{]*)\)\s*\{""")
private val STRING_LITERAL = Regex(""""([^"]*)"""")

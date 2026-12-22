package app.katari.tools.uikitgallery.capture

import app.katari.tools.uikitgallery.story.Story

/** The components the ui-kit skill's [index] names in its Component column that no story shows. */
fun componentsWithoutStory(index: String, stories: List<Story>): List<String> {
    val shown = stories.flatMap(Story::shows).toSet()
    return index.lineSequence()
        .filter { it.startsWith("| ") }
        .mapNotNull { it.split(" | ").getOrNull(COMPONENT_COLUMN) }
        .flatMap { cell -> COMPONENT.findAll(cell).map { it.groupValues[1] } }
        .distinct()
        .filterNot { it in shown }
        .toList()
}

private const val COMPONENT_COLUMN = 1
private val COMPONENT = Regex("`([^`]+)`")

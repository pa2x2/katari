package app.katari.tools.uikitgallery.story

import androidx.compose.runtime.Composable

/**
 * One page of the gallery: a component, or a few that belong together, in the states worth looking at. [shows] names
 * the kit composables on it as the ui-kit skill's component index does; `checkUiKitBoundaries` fails while one that
 * draws something is on no page.
 */
class Story(
    /** Names the capture's files and picks the story on the command line, such as `button-styles`. */
    val id: String,
    val title: String,
    val shows: List<String>,
    val layout: StoryLayout,
    val content: @Composable () -> Unit,
)

enum class StoryLayout {
    /** Components one under another, each under a caption, on a page that scrolls. */
    Specimens,

    /** A component that takes the window itself, such as a sheet, a dialog or a screen. */
    Window,
}

class StoryGroup(val title: String, val stories: List<Story>)

fun specimens(id: String, title: String, vararg shows: String, content: @Composable () -> Unit): Story =
    Story(id, title, shows.asList(), StoryLayout.Specimens, content)

fun window(id: String, title: String, vararg shows: String, content: @Composable () -> Unit): Story =
    Story(id, title, shows.asList(), StoryLayout.Window, content)

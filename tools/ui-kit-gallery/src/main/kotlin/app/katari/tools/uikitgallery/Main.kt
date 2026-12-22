package app.katari.tools.uikitgallery

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import app.katari.presentation.kit.shortcut.KeyboardShortcutRegistry
import app.katari.tools.uikitgallery.stage.Stage
import app.katari.tools.uikitgallery.stage.StageSettings
import app.katari.tools.uikitgallery.stage.StageTheme
import app.katari.tools.uikitgallery.stories.StoryGroups
import app.katari.tools.uikitgallery.window.GalleryControls

fun main() = application {
    var story by remember { mutableStateOf(StoryGroups.first().stories.first()) }
    var settings by remember { mutableStateOf(StageSettings()) }
    val controlsKeys = remember { KeyboardShortcutRegistry() }
    val stageKeys = remember { KeyboardShortcutRegistry() }

    Window(
        onCloseRequest = ::exitApplication,
        state = rememberWindowState(
            position = WindowPosition.PlatformDefault,
            size = windowSize(CONTROLS_WIDTH, CONTROLS_HEIGHT),
        ),
        title = "UI kit gallery",
        onPreviewKeyEvent = controlsKeys::onKeyEvent,
    ) {
        StageTheme(StageSettings(theme = settings.theme, dark = settings.dark, mouse = true), controlsKeys) {
            GalleryControls(story, onStoryPick = { story = it }, settings, onSettingsChange = { settings = it })
        }
    }

    // A window of its own rather than a frame beside the list, so sheets, dialogs, menus and the kit's window layouts
    // take the size it stands for
    val stageWindow = rememberWindowState(size = windowSize(settings.size.width, settings.size.height))
    LaunchedEffect(settings.size) { stageWindow.size = windowSize(settings.size.width, settings.size.height) }
    Window(
        onCloseRequest = ::exitApplication,
        state = stageWindow,
        title = story.title,
        onPreviewKeyEvent = stageKeys::onKeyEvent,
    ) {
        Stage(story, settings, stageKeys)
    }
}

private fun windowSize(width: Int, height: Int) = DpSize(width.dp, height.dp)

private const val CONTROLS_WIDTH = 440
private const val CONTROLS_HEIGHT = 900

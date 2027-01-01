package app.katari.tools.uikitgallery.stage

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import app.katari.presentation.kit.content.ProvideTextRole
import app.katari.presentation.kit.feedback.AppMessages
import app.katari.presentation.kit.feedback.AppMessagesHost
import app.katari.presentation.kit.feedback.LocalAppMessages
import app.katari.presentation.kit.focus.KeyboardFocusHost
import app.katari.presentation.kit.pointer.ProvideWindowHasMouse
import app.katari.presentation.kit.shortcut.KeyboardShortcutRegistry
import app.katari.presentation.kit.shortcut.KeyboardShortcutsHost
import app.katari.presentation.kit.surface.ContentOn
import app.katari.presentation.kit.surface.Surface
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.LocalKatariThemeGraph
import app.katari.presentation.kit.theme.TextRole
import app.katari.tools.uikitgallery.story.Story
import app.katari.tools.uikitgallery.story.StoryLayout

/** The settings of the stage around, for a story that shows the kit under others beside them. */
val LocalStageSettings = compositionLocalOf<StageSettings> { error("No stage around this composition") }

/**
 * [story] in a window of its own, themed as the app's root themes a screen. [shortcuts] gets the window's keys.
 * [onContentHeight] tells how tall a page of specimens is in pixels, for a capture to be cut to it.
 */
@Composable
fun Stage(
    story: Story,
    settings: StageSettings,
    shortcuts: KeyboardShortcutRegistry = remember { KeyboardShortcutRegistry() },
    onContentHeight: (Int) -> Unit = {},
) {
    StageTheme(settings, shortcuts) {
        Surface(Modifier.fillMaxSize()) {
            // A story picked after another starts afresh, scrolled to its top
            key(story.id) {
                when (story.layout) {
                    StoryLayout.Specimens -> Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                    ) {
                        Column(
                            Modifier.fillMaxWidth()
                                .onSizeChanged { onContentHeight(it.height) }
                                .padding(top = KatariTheme.spacing.l),
                        ) { story.content() }
                    }
                    StoryLayout.Window -> story.content()
                }
            }
        }
    }
}

@Composable
fun StageTheme(settings: StageSettings, shortcuts: KeyboardShortcutRegistry, content: @Composable () -> Unit) {
    val graph = remember(settings) { GalleryThemeGraph(settings) }
    val messages = remember { AppMessages() }
    val density = LocalDensity.current
    val stageDensity = remember(density, settings) { Density(density.density, settings.fontScale.scale) }
    CompositionLocalProvider(
        LocalStageSettings provides settings,
        LocalKatariThemeGraph provides graph,
        LocalAppMessages provides messages,
        LocalDensity provides stageDensity,
    ) {
        KatariTheme {
            // Inside the theme, which lays out by the app's language
            CompositionLocalProvider(
                LocalLayoutDirection provides if (settings.rightToLeft) LayoutDirection.Rtl else LayoutDirection.Ltr,
            ) {
                ContentOn(SurfaceContainer.Background) {
                    ProvideTextRole(TextRole.Supporting) {
                        ProvideWindowHasMouse(settings.mouse) {
                            KeyboardFocusHost {
                                KeyboardShortcutsHost(shortcuts) { AppMessagesHost(messages, content) }
                            }
                        }
                    }
                }
            }
        }
    }
}

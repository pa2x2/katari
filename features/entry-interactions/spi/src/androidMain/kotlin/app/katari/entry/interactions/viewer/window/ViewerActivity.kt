package app.katari.entry.interactions.viewer.window

import android.app.assist.AssistContent
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.core.net.toUri
import app.katari.core.metro.metroGraph
import app.katari.entry.interactions.runtime.EntryInteractionActivity
import app.katari.entry.interactions.runtime.EntryInteractionActivityGraph
import app.katari.entry.interactions.runtime.registerEntryInteractionSecureScreen
import app.katari.entry.interactions.runtime.setEntryInteractionContent
import app.katari.presentation.kit.feedback.ScreenMessagesHost
import app.katari.presentation.kit.navigation.slideInOverPrevious
import app.katari.presentation.kit.navigation.slideOutToPrevious
import androidx.compose.ui.input.key.KeyEvent as ComposeKeyEvent

/**
 * An activity that a viewer fills from edge to edge: it slides over the screen it was opened from, is kept out of
 * screenshots as the app is, and gives the viewer its window and ways out ([setViewerContent]).
 */
abstract class ViewerActivity : EntryInteractionActivity() {
    private lateinit var viewerWindow: ActivityViewerWindow

    override fun onCreate(savedInstanceState: Bundle?) {
        val graph = metroGraph<EntryInteractionActivityGraph>()
        registerEntryInteractionSecureScreen(graph.readerBasePreferences, graph.securityPreferences)
        slideInOverPrevious()
        enableEdgeToEdge()
        viewerWindow = ActivityViewerWindow(this)
        super.onCreate(savedInstanceState)
    }

    protected fun setViewerContent(content: @Composable (ViewerNavigation, ViewerWindow) -> Unit) {
        val navigation = ActivityViewerNavigation(this)
        val view = ComposeView(this)
        setContentView(SelectionToolbarHost(this, viewerWindow.selectionToolbarAvoidance).apply { addView(view) })
        view.setEntryInteractionContent {
            // The activity is no navigation screen, which would bring messages of its own
            ScreenMessagesHost { content(navigation, viewerWindow) }
        }
    }

    override fun onResume() {
        super.onResume()
        viewerWindow.systemBars.apply()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) viewerWindow.systemBars.apply()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean =
        viewerWindow.onKey(ComposeKeyEvent(event)) || super.dispatchKeyEvent(event)

    override fun onProvideAssistContent(outContent: AssistContent) {
        super.onProvideAssistContent(outContent)
        viewerWindow.webPage?.let { outContent.webUri = it.toUri() }
    }

    override fun finish() {
        super.finish()
        slideOutToPrevious()
    }

    override fun onDestroy() {
        viewerWindow.systemBars.release()
        viewerWindow.selectionToolbarAvoidance.clear()
        super.onDestroy()
    }
}

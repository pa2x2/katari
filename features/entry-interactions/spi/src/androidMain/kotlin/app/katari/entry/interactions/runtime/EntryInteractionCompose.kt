package app.katari.entry.interactions.runtime

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import app.katari.core.metro.metroGraph

/** Hosts processor-owned Compose UI under the application's root ([EntryInteractionCompositionRoot]). */
fun ComponentActivity.setEntryInteractionContent(content: @Composable () -> Unit) {
    val root = metroGraph<EntryInteractionActivityGraph>().entryInteractionCompositionRoot
    setContent {
        root.Content(content)
    }
}

/** Hosts processor-owned Compose UI in a view of the reader's own, under the application's root. */
fun ComposeView.setEntryInteractionContent(content: @Composable () -> Unit) {
    setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
    val root = context.metroGraph<EntryInteractionActivityGraph>().entryInteractionCompositionRoot
    setContent { root.Content(content) }
}

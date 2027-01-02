package app.katari.entry.interactions.runtime

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import app.katari.core.metro.metroGraph

/** Hosts a viewer's Compose UI in a view of its own, under the application's root ([EntryInteractionCompositionRoot]). */
fun ComposeView.setEntryInteractionContent(content: @Composable () -> Unit) {
    setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
    val root = context.metroGraph<EntryInteractionActivityGraph>().entryInteractionCompositionRoot
    setContent { root.Content(content) }
}

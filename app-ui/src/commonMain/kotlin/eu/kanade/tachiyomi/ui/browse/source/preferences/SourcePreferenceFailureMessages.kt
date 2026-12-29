package eu.kanade.tachiyomi.ui.browse.source.preferences

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.katari.core.platform.currentPlatformContext
import app.katari.presentation.kit.feedback.rememberScreenMessages
import app.katari.ui.di.LocalAppUiGraph

/** Tells on the screen or sheet around it that [sourceId]'s own code failed on its settings, which [host] holds. */
@Composable
internal fun SourcePreferenceFailureMessages(sourceId: Long, host: SourcePreferenceHost) {
    val context = currentPlatformContext()
    val errorMessages = LocalAppUiGraph.current.sourceErrorMessages
    val messages = rememberScreenMessages()
    val failure by host.failure.collectAsState()
    LaunchedEffect(failure) {
        failure?.let { messages.show(errorMessages.message(context, it, sourceId), long = true) }
    }
}

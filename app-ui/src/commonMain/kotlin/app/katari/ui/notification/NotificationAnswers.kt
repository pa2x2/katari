package app.katari.ui.notification

import app.katari.core.metro.AppCoroutineScope
import app.katari.core.platform.PlatformContext
import app.katari.core.platform.link.LinkOpener
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.ui.main.destination.HomeDestinations
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File

/**
 * Carries out what a notification's answer asks for, for a [NotificationPoster] whose system hands the answer to the
 * running app. What a platform's system answers itself, such as Android opening a link, never gets here.
 */
@Inject
class NotificationAnswers(
    private val context: PlatformContext,
    private val linkOpener: LinkOpener,
    // Both need the profile manager, which sets up work that posts notifications
    private val destinations: Lazy<HomeDestinations>,
    private val commands: Lazy<NotificationCommandRunner>,
    @AppCoroutineScope private val scope: CoroutineScope,
) {
    /** [bringForward] shows the app's window for an answer that opens something in it, on the main thread. */
    fun carryOut(response: NotificationResponse, bringForward: () -> Unit = {}) {
        when (response) {
            is NotificationResponse.Open -> scope.launch(Dispatchers.Main) {
                bringForward()
                destinations.value.open(response.destination)
            }
            is NotificationResponse.OpenLink -> scope.launch { linkOpener.open(context, response.url) }
            is NotificationResponse.OpenFile ->
                scope.launch { linkOpener.open(context, File(response.path).toURI().toString()) }
            // Only the system's share sheet answers it
            is NotificationResponse.Share -> Unit
            is NotificationResponse.Show -> scope.launch(Dispatchers.Main) {
                bringForward()
                response.action()
            }
            is NotificationResponse.Run -> scope.launch { response.action() }
            is NotificationResponse.Apply -> scope.launch { commands.value.carryOut(response.command) }
        }
    }
}

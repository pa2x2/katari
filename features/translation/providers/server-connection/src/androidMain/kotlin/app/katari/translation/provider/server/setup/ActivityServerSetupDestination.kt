package app.katari.translation.provider.server.setup

import android.content.Context
import android.content.Intent

/**
 * Opens a provider's setup screen in its [ProviderSetupShell], as a task of its own over whatever asked for it: a new
 * document, as a new task alone opens in the small window of a video playing in picture-in-picture.
 */
internal class ActivityServerSetupDestination(
    private val context: Context,
    shells: Set<ProviderSetupShell>,
) : ServerSetupDestination {
    private val activities = shells.associate { it.screen to it.activity }

    override suspend fun open(screen: ProviderSetupScreen): Boolean {
        val activity = activities[screen::class] ?: return false
        return runCatching {
            context.startActivity(
                Intent(context, activity)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NEW_DOCUMENT),
            )
        }.isSuccess
    }
}

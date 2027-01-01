package eu.kanade.presentation.more.settings.screen.imageenhancement.server

import androidx.compose.runtime.Composable
import app.katari.enhancement.api.server.ImageEnhancementServer
import app.katari.enhancement.api.server.ImageEnhancementServerConnection
import eu.kanade.presentation.more.settings.Preference
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.stringResource

/** The servers of the user's own that upscale pages, each opening its setup. */
@Composable
internal fun serversGroup(
    servers: List<ImageEnhancementServer>,
    onOpen: (ImageEnhancementServer) -> Unit,
): Preference.PreferenceGroup = Preference.PreferenceGroup(
    title = stringResource(MR.strings.image_enhancement_servers),
    visible = servers.isNotEmpty(),
    preferenceItems = servers.map { server ->
        Preference.PreferenceItem.TextPreference(
            title = stringResource(server.provider.name),
            subtitle = serverState(server.connection),
            opensPage = true,
            onClick = { onOpen(server) },
        )
    },
)

@Composable
private fun serverState(connection: ImageEnhancementServerConnection?): String {
    val state = stringResource(
        if (connection?.tested == true) MR.strings.engine_status_ready else MR.strings.engine_status_setup_required,
    )
    return listOfNotNull(connection?.address, state).joinToLine()
}

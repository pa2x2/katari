package eu.kanade.presentation.more.settings.screen.data

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.progress.LinearProgressIndicator
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.fileSize
import tachiyomi.presentation.core.i18n.stringResource

/** A storage by its name, with a bar of how full it is and how much of it is free. */
@Composable
fun StorageSpaceRow(volumes: StorageVolumes, volume: StorageVolume) {
    val space by produceState(StorageSpace(availableBytes = 0, totalBytes = 0), volume) {
        value = withContext(Dispatchers.IO) { volumes.space(volume.root) }
    }
    val available = space.availableBytes
    val total = space.totalBytes

    SettingsRow(
        title = volume.name,
        below = {
            Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs)) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    progress = { if (total > 0) 1 - (available / total.toFloat()) else 0f },
                )
                Text(
                    text = stringResource(MR.strings.disk_space_free_of_total, fileSize(available), fileSize(total)),
                    role = TextRole.Supporting,
                )
            }
        },
    )
}

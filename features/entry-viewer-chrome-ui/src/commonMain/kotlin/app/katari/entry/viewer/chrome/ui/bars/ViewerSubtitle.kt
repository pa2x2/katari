package app.katari.entry.viewer.chrome.ui.bars

import androidx.compose.runtime.Composable
import dev.icerock.moko.resources.StringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The subtitle a viewer's top panel shows under the entry's [title]: the chapter or episode's [name], or its [number]
 * through [numberLabel] ("Chapter %1$s") where the name only repeats the title, as a one-chapter entry's often does.
 * Without a [number], a repeated name leaves no subtitle.
 */
@Composable
fun viewerSubtitle(title: String?, name: String?, number: String?, numberLabel: StringResource): String? {
    if (name == null || title == null || !name.trim().equals(title.trim(), ignoreCase = true)) return name
    return number?.let { stringResource(numberLabel, it) }
}

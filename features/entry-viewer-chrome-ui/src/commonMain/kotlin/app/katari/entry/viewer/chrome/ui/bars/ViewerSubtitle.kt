package app.katari.entry.viewer.chrome.ui.bars

import androidx.compose.runtime.Composable
import dev.icerock.moko.resources.StringResource
import tachiyomi.domain.entry.model.formatChapterNumber
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The subtitle a viewer's top panel shows under the entry's [title]: the chapter or episode's [name], or its [number]
 * through [numberLabel] ("Chapter %1$s") where the name only repeats the title, as a one-chapter entry's often does. A
 * negative [number] is unknown, so a repeated name then leaves no subtitle.
 */
@Composable
fun viewerSubtitle(title: String?, name: String?, number: Double, numberLabel: StringResource): String? {
    if (name == null || title == null || !name.trim().equals(title.trim(), ignoreCase = true)) return name
    return if (number >= 0) stringResource(numberLabel, formatChapterNumber(number)) else null
}

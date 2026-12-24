package eu.kanade.tachiyomi.ui.video.player.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.entry.interactions.viewer.missingsource.MissingSourceFix
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.ViewList
import app.katari.icons.materialsymbols.rounded.Extension
import app.katari.icons.materialsymbols.rounded.Settings
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.feedback.ProblemAction
import app.katari.presentation.kit.focus.firstKeyTakesOffer
import eu.kanade.tachiyomi.ui.video.player.VideoPlayerProblem
import eu.kanade.tachiyomi.ui.video.player.recovery.VideoProblemAction
import eu.kanade.tachiyomi.ui.video.player.recovery.VideoSourceChoice
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The heading of [problem]'s screens: "Sign in to <source>" where the source asks for that, what a missing source's
 * [fix] says, else its cause's title.
 */
@Composable
internal fun problemTitle(problem: VideoPlayerProblem, fix: MissingSourceFix? = null): String =
    problem.signIn?.let { stringResource(MR.strings.sign_in_to, it.sourceName) }
        ?: fix?.title
        ?: stringResource(problem.cause.title)

/**
 * What [cause]'s screen says under its title, naming only buttons the screen has: how to use [choice] when another
 * stream may play, listing the [failedServers] when another server is the choice; else what [action] fixes; else the
 * cause's own explanation. A source that answers only once the person signs in ([signsIn]) says that instead, and a
 * missing one what its [fix] says.
 */
@Composable
internal fun problemExplanation(
    cause: VideoPlayerProblem.Cause,
    choice: VideoSourceChoice?,
    failedServers: List<String> = emptyList(),
    action: VideoProblemAction? = null,
    signsIn: Boolean = false,
    fix: MissingSourceFix? = null,
): String = when {
    fix != null -> fix.message
    signsIn -> stringResource(MR.strings.anime_problem_sign_in_explanation)
    choice != null && cause.switchHelps -> if (choice == VideoSourceChoice.Server && failedServers.isNotEmpty()) {
        stringResource(MR.strings.anime_problem_hint_servers_failed, failedServers.joinToString(separator = ", "))
    } else {
        sourceChoiceHint(choice)
    }
    action is VideoProblemAction.OpenEntry -> stringResource(MR.strings.anime_problem_not_found_episode_list)
    action is VideoProblemAction.OpenSourceSettings -> stringResource(
        MR.strings.anime_problem_torrent_only_source_settings,
    )
    else -> stringResource(cause.explanation)
}

@Composable
internal fun VideoProblemActionButton(action: VideoProblemAction, onClick: () -> Unit) {
    when (action) {
        VideoProblemAction.OpenExtensions -> Button(
            label = stringResource(MR.strings.label_extensions),
            onClick = onClick,
            style = ButtonStyle.Tonal,
            icon = MaterialSymbols.Rounded.Extension,
        )
        is VideoProblemAction.OpenEntry -> Button(
            label = stringResource(MR.strings.anime_problem_episode_list),
            onClick = onClick,
            style = ButtonStyle.Tonal,
            icon = MaterialSymbols.AutoMirroredRounded.ViewList,
        )
        is VideoProblemAction.OpenSourceSettings -> Button(
            label = stringResource(MR.strings.source_settings),
            onClick = onClick,
            style = ButtonStyle.Tonal,
            icon = MaterialSymbols.Rounded.Settings,
        )
    }
}

@Composable
internal fun MissingSourceFixButton(action: ProblemAction) {
    Button(
        label = action.label,
        onClick = action.onClick,
        modifier = Modifier.firstKeyTakesOffer(),
        icon = action.icon,
    )
}

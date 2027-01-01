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
import app.katari.presentation.kit.focus.takesOffer
import eu.kanade.tachiyomi.ui.video.player.VideoPlayerProblem
import eu.kanade.tachiyomi.ui.video.player.recovery.VideoProblemAction
import eu.kanade.tachiyomi.ui.video.player.recovery.VideoSourceChoice
import tachiyomi.domain.source.service.SourceFix
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToNames
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The heading of [problem]'s screens: "Sign in to <source>" where the source asks for that, what a missing source's
 * fix says ([missing]), else its cause's title.
 */
@Composable
internal fun problemTitle(problem: VideoPlayerProblem, missing: MissingSourceFix? = null): String =
    (problem.fix as? SourceFix.SignIn)?.let { stringResource(MR.strings.sign_in_to, it.sourceName) }
        ?: missing?.title
        ?: stringResource(problem.cause.title)

/**
 * What [problem]'s screen says under its title, naming only buttons the screen has: what the source needs of the person
 * first, in its own words where it wrote some; how to use [choice] when another stream may play, listing the
 * [failedServers] when another server is the choice; else what [action] or the source's settings fix; else the cause's
 * own explanation, if it has one. A missing source says what its fix does ([missing]).
 */
@Composable
internal fun problemExplanation(
    problem: VideoPlayerProblem,
    choice: VideoSourceChoice?,
    failedServers: List<String> = emptyList(),
    action: VideoProblemAction? = null,
    missing: MissingSourceFix? = null,
): String? {
    val fix = problem.fix
    val inSourceWords = (fix as? SourceFix.Settings)?.message ?: problem.sourceMessage
    return when {
        missing != null -> missing.message
        fix is SourceFix.SignIn -> stringResource(MR.strings.anime_problem_sign_in_explanation)
        inSourceWords != null -> inSourceWords
        choice != null && problem.cause.switchHelps ->
            if (choice == VideoSourceChoice.Server && failedServers.isNotEmpty()) {
                stringResource(
                    MR.strings.anime_problem_hint_servers_failed,
                    failedServers.joinToNames(),
                )
            } else {
                sourceChoiceHint(choice)
            }
        action is VideoProblemAction.OpenEntry -> stringResource(MR.strings.anime_problem_not_found_episode_list)
        fix is SourceFix.Settings -> stringResource(MR.strings.anime_problem_torrent_only_source_settings)
        else -> problem.explanation?.let { stringResource(it) }
    }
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
    }
}

@Composable
internal fun SourceFixButton(action: ProblemAction) {
    Button(
        label = action.label,
        onClick = action.onClick,
        modifier = Modifier.takesOffer(action.label, action.onClick),
        icon = action.icon,
    )
}

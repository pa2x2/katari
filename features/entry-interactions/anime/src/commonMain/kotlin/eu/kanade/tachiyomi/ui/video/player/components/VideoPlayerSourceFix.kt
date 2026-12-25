package eu.kanade.tachiyomi.ui.video.player.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import app.katari.entry.ui.source.SourceFixer
import app.katari.presentation.kit.feedback.ProblemAction
import eu.kanade.tachiyomi.ui.video.player.VideoPlayerProblem

/** Opens what a source needs of the person, then the episode again; provided around the player's screens. */
internal val LocalVideoPlayerSourceFixer = staticCompositionLocalOf<SourceFixer> { error("No SourceFixer provided") }

/** The button leading to [VideoPlayerProblem.fix]; null when the source asks nothing. */
@Composable
internal fun VideoPlayerProblem.fixAction(): ProblemAction? = fix?.let(LocalVideoPlayerSourceFixer.current::action)

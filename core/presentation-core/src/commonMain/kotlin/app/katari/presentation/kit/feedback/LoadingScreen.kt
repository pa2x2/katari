package app.katari.presentation.kit.feedback

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.layout.LocalContentSides
import app.katari.presentation.kit.layout.sidesPadding
import app.katari.presentation.kit.progress.LoadingIndicator
import app.katari.presentation.kit.progress.WavyProgressIndicator
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole

/**
 * Fills the space while its content loads. [message] names the step the wait is on, [progress] (0..1) adds a bar under
 * it while that step knows how far it has got, and [action] offers a way past the wait under both. The indicator stays
 * at the centre whatever shows under it, so steps coming and going never move it. [subject] stands above it, a
 * [LoadingSubject] saying what is being opened. [onMedia] draws it over video or
 * artwork in the media tones.
 */
@Composable
fun LoadingScreen(
    modifier: Modifier = Modifier,
    message: String? = null,
    progress: (() -> Float)? = null,
    onMedia: Boolean = false,
    subject: (@Composable () -> Unit)? = null,
    action: (@Composable () -> Unit)? = null,
) {
    val indicatorTone = if (onMedia) ContentTone.OnMedia else ContentTone.Primary
    // Centred in the screen's frame, as the content it stands for will be
    val framed = modifier.sidesPadding(LocalContentSides.current)
    if (message == null && progress == null && subject == null && action == null) {
        // Also laid out where the height is unbounded, such as inside a dialog, which the weighted column can't be.
        Box(modifier = framed.fillMaxSize(), contentAlignment = Alignment.Center) {
            LoadingIndicator(tone = indicatorTone)
        }
        return
    }
    Column(
        modifier = framed.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Equal weights above and below keep the indicator centred however tall the status under it grows.
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = KatariTheme.spacing.xl, vertical = KatariTheme.spacing.l),
            contentAlignment = Alignment.BottomCenter,
        ) {
            subject?.invoke()
        }
        LoadingIndicator(tone = indicatorTone)
        Column(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = StatusWidth)
                .padding(horizontal = KatariTheme.spacing.xl)
                .padding(top = KatariTheme.spacing.l),
            verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.l),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            message?.let {
                Text(
                    text = it,
                    role = TextRole.Body,
                    tone = if (onMedia) ContentTone.OnMediaVariant else ContentTone.Secondary,
                    textAlign = TextAlign.Center,
                )
            }
            progress?.let { WavyProgressIndicator(progress = it) }
            action?.invoke()
        }
    }
}

/**
 * What a [LoadingScreen] waits for, such as the film being opened: its [picture], which gives up height for the words
 * under it in a low window, its title and a line about it. Leave the picture out where what is being opened has none of
 * its own, such as a chapter.
 */
@Composable
fun LoadingSubject(
    title: String,
    caption: String?,
    picture: (@Composable (Modifier) -> Unit)? = null,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        picture?.invoke(
            Modifier
                .weight(1f, fill = false)
                .sizeIn(maxWidth = SubjectPictureMaxWidth, maxHeight = SubjectPictureMaxHeight),
        )
        Text(
            text = title,
            modifier = Modifier.widthIn(max = StatusWidth).padding(top = KatariTheme.spacing.m),
            role = TextRole.DetailTitle,
            textAlign = TextAlign.Center,
            overflow = TextOverflow.Ellipsis,
            maxLines = 2,
        )
        caption?.let {
            Text(
                text = it,
                role = TextRole.Body,
                tone = ContentTone.Secondary,
                textAlign = TextAlign.Center,
                overflow = TextOverflow.Ellipsis,
                maxLines = 1,
            )
        }
    }
}

private val StatusWidth = 320.dp

// A wide still reaches the width first, a tall cover the height
private val SubjectPictureMaxWidth = 280.dp
private val SubjectPictureMaxHeight = 220.dp

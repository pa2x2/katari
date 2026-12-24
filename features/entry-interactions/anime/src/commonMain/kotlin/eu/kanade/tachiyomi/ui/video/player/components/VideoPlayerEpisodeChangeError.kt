package eu.kanade.tachiyomi.ui.video.player.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.entry.interactions.viewer.missingsource.MissingSourceFix
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Error
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.focus.firstKeyTakesOffer
import app.katari.presentation.kit.surface.Card
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Why another episode couldn't be opened, shown over the episode that stays on screen, with [sourceChoice] when its
 * source listed another server, dub, quality or stream to open it with.
 */
@Composable
internal fun VideoPlayerEpisodeChangeError(
    episodeName: String,
    title: String,
    explanation: String,
    onDismiss: () -> Unit,
    onOpenWebView: (() -> Unit)?,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    sourceChoice: SourceChoiceAction? = null,
    /** Opens the sign-in page of a source that answers only once the person signs in, in the web view's place. */
    onSignIn: (() -> Unit)? = null,
    /** Brings back a missing source, after which the episode opens by itself. */
    fix: MissingSourceFix? = null,
) {
    val spacing = KatariTheme.spacing
    Card(modifier = modifier.widthIn(max = KatariTheme.sizes.readableWidth)) {
        Row(
            modifier = Modifier.padding(start = spacing.l, top = spacing.l, end = spacing.l),
            horizontalArrangement = Arrangement.spacedBy(spacing.m),
        ) {
            Icon(imageVector = MaterialSymbols.Rounded.Error, contentDescription = null, tone = ContentTone.Error)
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                Text(
                    text = stringResource(MR.strings.open_failed_named, episodeName),
                    role = TextRole.SectionTitle,
                )
                Text(text = title, role = TextRole.Supporting)
                Text(text = explanation, role = TextRole.Supporting, tone = ContentTone.Secondary)
            }
        }
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.s, vertical = spacing.s),
            horizontalArrangement = Arrangement.spacedBy(spacing.xs, Alignment.End),
        ) {
            Button(label = stringResource(MR.strings.action_close), onClick = onDismiss, style = ButtonStyle.Text)
            sourceChoice?.let { SourceChoiceButton(it, style = ButtonStyle.Text) }
            onSignIn?.let {
                Button(
                    label = stringResource(MR.strings.action_sign_in),
                    onClick = it,
                    modifier = Modifier.firstKeyTakesOffer(),
                )
            } ?: onOpenWebView?.let {
                Button(
                    label = stringResource(MR.strings.action_open_in_web_view),
                    onClick = it,
                    style = ButtonStyle.Text,
                )
            }
            if (fix != null) {
                fix.action?.let { MissingSourceFixButton(it) }
            } else {
                Button(
                    label = stringResource(MR.strings.action_retry),
                    onClick = onRetry,
                    modifier = if (onSignIn != null) Modifier else Modifier.firstKeyTakesOffer(),
                    style = if (onSignIn != null) ButtonStyle.Text else ButtonStyle.Filled,
                )
            }
        }
    }
}

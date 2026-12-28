package app.katari.presentation.kit.surface

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Info
import app.katari.icons.materialsymbols.rounded.Warning
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonSize
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.list.LocalRowGroupContainer
import app.katari.presentation.kit.list.TrailingControlsLayout
import app.katari.presentation.kit.progress.WavyProgressIndicator
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole

/** What a [NoticeCard] tells: something worth knowing, or something that may go wrong. */
enum class NoticeTone { Info, Warning }

/**
 * A notice or warning that sits among a screen's or sheet's cards, inset like them, such as an extension no store
 * updates any more or a source paused for library updates. [icon] replaces the tone's own icon, such as a check mark on
 * Info for work that finished well. [onClick] makes the whole card the way to resolve it, such as granting a
 * permission; [actionLabel] instead puts one action at its end, such as Resume. [dismissLabel] puts a way to put the
 * notice off before that action, such as Not now on the Library's suggestion to install missing extensions. The actions
 * stay beside the text while it keeps a readable line, and go under it where they would squeeze it. [progress] (0..1)
 * adds a bar under the text for work the notice follows, such as a restore. [detail] follows the text in smaller type,
 * such as what gets waiting downloads going again under what they wait for. Use it instead of a card with an icon of
 * your own.
 */
@Composable
fun NoticeCard(
    text: String,
    tone: NoticeTone,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    onClick: (() -> Unit)? = null,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
    dismissLabel: String? = null,
    onDismiss: () -> Unit = {},
    progress: (() -> Float)? = null,
    detail: String? = null,
) {
    val spacing = KatariTheme.spacing
    val content: @Composable () -> Unit = {
        if (actionLabel != null || dismissLabel != null) {
            TrailingControlsLayout(
                leading = { NoticeIcon(icon, tone) },
                words = { NoticeText(text, detail) },
                trailing = {
                    FlowRow(horizontalArrangement = Arrangement.End) {
                        dismissLabel?.let {
                            Button(label = it, onClick = onDismiss, style = ButtonStyle.Text, size = ButtonSize.Small)
                        }
                        actionLabel?.let {
                            Button(label = it, onClick = onAction, style = ButtonStyle.Text, size = ButtonSize.Small)
                        }
                    }
                },
                leadingGap = spacing.m,
                trailingGap = spacing.s,
                lineGap = spacing.s,
                textMargin = spacing.s,
                textEndInset = spacing.l - spacing.xs,
                // As in a notice without actions, the icon heads the text rather than sitting beside its middle
                leadingAtFirstLine = true,
                keepsReadableLine = true,
                below = {
                    if (progress != null) {
                        WavyProgressIndicator(Modifier.fillMaxWidth(), progress = progress, onContainer = true)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = spacing.l, end = spacing.xs, top = spacing.xs, bottom = spacing.xs),
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.l, vertical = spacing.m),
                horizontalArrangement = Arrangement.spacedBy(spacing.m),
            ) {
                NoticeIcon(icon, tone)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.s)) {
                    NoticeText(text, detail)
                    if (progress != null) {
                        WavyProgressIndicator(Modifier.fillMaxWidth(), progress = progress, onContainer = true)
                    }
                }
            }
        }
    }
    val inset = modifier.padding(horizontal = spacing.m)
    val container = when (tone) {
        NoticeTone.Info -> LocalRowGroupContainer.current
        NoticeTone.Warning -> SurfaceContainer.WarningContainer
    }
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = inset,
            container = container,
            shape = KatariTheme.shapes.large,
            outlined = true,
            content = content,
        )
    } else {
        Surface(
            modifier = inset,
            container = container,
            shape = KatariTheme.shapes.large,
            outlined = true,
            content = content,
        )
    }
}

@Composable
private fun NoticeIcon(icon: ImageVector?, tone: NoticeTone) {
    Icon(
        icon ?: tone.icon,
        contentDescription = null,
        // An Info notice is filled like the cards around it, so its icon is what sets it apart
        tone = when (tone) {
            NoticeTone.Info -> ContentTone.Primary
            NoticeTone.Warning -> ContentTone.Inherit
        },
    )
}

@Composable
private fun NoticeText(text: String, detail: String?) {
    Column {
        Text(text = text, role = TextRole.Body)
        if (detail != null) Text(text = detail, role = TextRole.Supporting)
    }
}

private val NoticeTone.icon: ImageVector
    get() = when (this) {
        NoticeTone.Info -> MaterialSymbols.Rounded.Info
        NoticeTone.Warning -> MaterialSymbols.Rounded.Warning
    }

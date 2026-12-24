package app.katari.presentation.kit.feedback

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.paddingFromBaseline
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEachIndexed
import app.katari.presentation.kit.button.StackedActionButton
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.focus.firstKeyLandsHere
import app.katari.presentation.kit.layout.LocalContentSides
import app.katari.presentation.kit.layout.sidesPadding
import app.katari.presentation.kit.mascot.Pon
import app.katari.presentation.kit.mascot.PonCut
import app.katari.presentation.kit.mascot.PonPose
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.presentation.kit.window.currentWindowLayout
import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** Why there is nothing to show, which decides how Pon looks above the message. */
enum class EmptyReason(internal val pose: PonPose) {
    /** Nothing has been added here, such as an empty library or no categories. */
    Nothing(PonPose.Empty),

    /** Nothing has happened lately, such as no recent updates or no downloads queued. */
    NothingRecent(PonPose.Asleep),

    /** A search or filter matched nothing. */
    NoMatch(PonPose.Search),
}

data class EmptyScreenAction(
    val stringRes: StringResource,
    val icon: ImageVector,
    val onClick: () -> Unit,
)

@Composable
fun EmptyScreen(
    stringRes: StringResource,
    modifier: Modifier = Modifier,
    reason: EmptyReason = EmptyReason.Nothing,
    actions: List<EmptyScreenAction>? = null,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    EmptyScreen(
        message = stringResource(stringRes),
        modifier = modifier,
        reason = reason,
        actions = actions,
        content = content,
    )
}

/**
 * Fills a screen whose whole content is empty, with Pon showing the [reason], a [message] and optional [actions],
 * centred in the screen's frame. A window too short for the whole of Pon gets its bust, so the message and actions stay
 * in view. Something that failed is a problem instead, not an empty screen.
 */
@Composable
fun EmptyScreen(
    message: String,
    modifier: Modifier = Modifier,
    reason: EmptyReason = EmptyReason.Nothing,
    actions: List<EmptyScreenAction>? = null,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .sidesPadding(LocalContentSides.current)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = KatariTheme.spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Pon(reason.pose, if (currentWindowLayout().isShort) PonCut.Bust else PonCut.Whole)
        Text(
            text = message,
            modifier = Modifier.paddingFromBaseline(top = KatariTheme.spacing.xl),
            role = TextRole.Body,
            tone = ContentTone.Secondary,
            textAlign = TextAlign.Center,
        )

        EmptyActions(actions, Modifier.padding(top = KatariTheme.spacing.xl))

        content()
    }
}

/**
 * Says that a list, picker or sheet section has nothing to show, such as a search with no matches, with Pon's bust
 * showing the [reason], and optional [actions] under the message, such as asking more sources above sources that failed
 * in global search. A screen whose whole content is empty is an [EmptyScreen].
 */
@Composable
fun NoResults(
    modifier: Modifier = Modifier,
    message: String = stringResource(MR.strings.no_results_found),
    reason: EmptyReason = EmptyReason.NoMatch,
    actions: List<EmptyScreenAction>? = null,
) {
    Column(
        modifier = modifier
            .sidesPadding(LocalContentSides.current)
            .fillMaxWidth()
            .padding(horizontal = KatariTheme.spacing.rowInset, vertical = KatariTheme.spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs),
    ) {
        Pon(reason.pose, PonCut.SmallBust)
        Text(message, role = TextRole.Body, tone = ContentTone.Secondary, textAlign = TextAlign.Center)
        EmptyActions(actions, Modifier.padding(top = KatariTheme.spacing.m))
    }
}

@Composable
private fun EmptyActions(actions: List<EmptyScreenAction>?, modifier: Modifier) {
    if (actions.isNullOrEmpty()) return
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s)) {
        actions.fastForEachIndexed { index, action ->
            StackedActionButton(
                modifier = Modifier
                    // The focus frame of one alone would run across the whole screen
                    .weight(1f, fill = actions.size > 1)
                    .widthIn(min = EmptyActionMinWidth)
                    .then(if (index == 0) Modifier.firstKeyLandsHere() else Modifier),
                label = stringResource(action.stringRes),
                icon = action.icon,
                onClick = action.onClick,
            )
        }
    }
}

private val EmptyActionMinWidth = 160.dp

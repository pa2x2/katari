package app.katari.entry.viewer.chrome.ui.transition

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import app.katari.entry.viewer.chrome.ui.lock.chapterLock
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.AccountCircle
import app.katari.icons.materialsymbols.rounded.Error
import app.katari.icons.materialsymbols.rounded.Info
import app.katari.icons.materialsymbols.rounded.Lock
import app.katari.icons.materialsymbols.rounded.Refresh
import app.katari.icons.materialsymbols.roundedfilled.CheckCircle
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.feedback.ProblemAction
import app.katari.presentation.kit.feedback.ProblemCard
import app.katari.presentation.kit.focus.firstKeyTakesOffer
import app.katari.presentation.kit.list.ChapterLock
import app.katari.presentation.kit.list.MarkerLine
import app.katari.presentation.kit.mascot.Pon
import app.katari.presentation.kit.mascot.PonCut
import app.katari.presentation.kit.mascot.PonFace
import app.katari.presentation.kit.mascot.PonPose
import app.katari.presentation.kit.progress.LoadingIndicator
import app.katari.presentation.kit.surface.Card
import app.katari.presentation.kit.surface.CardStyle
import app.katari.presentation.kit.surface.ContentOn
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.time.Clock

data class ReaderEntryChildTransitionItem(
    val name: String,
    /** Who made it, such as its scanlators. */
    val credit: String? = null,
    /** The tag of the language it is in, while the reader's children are in several. */
    val language: String? = null,
    val availableOffline: Boolean = false,
) {
    val details: String?
        get() = listOfNotNull(language?.uppercase(), credit?.takeIf(String::isNotBlank))
            .joinToString(" • ")
            .takeIf(String::isNotEmpty)
}

sealed interface ReaderEntryChildTransitionLoadState {
    data object Idle : ReaderEntryChildTransitionLoadState

    data class Loading(val message: String) : ReaderEntryChildTransitionLoadState

    /**
     * [onSignIn] opens the sign-in page of a source that answers only once the person signs in; [fix] brings back a
     * missing source.
     */
    data class Failed(
        val message: String,
        val onSignIn: (() -> Unit)? = null,
        val fix: ProblemAction? = null,
    ) : ReaderEntryChildTransitionLoadState
}

/** The next child when it, and every one after it, is locked at its source, so reading can't go on to it. */
data class ReaderEntryChildTransitionLockedChild(
    val name: String,
    val lock: ChapterLock,
    /** Opens its page at the source, where it can be unlocked; null where the app has no web view. */
    val onOpenInWebView: (() -> Unit)?,
)

/**
 * [chapter], locked at its source, as an end page names it, with [onOpenInWebView] opening its page; null when its lock
 * has opened by now.
 */
@Composable
fun lockedTransitionChild(
    chapter: EntryChapter,
    onOpenInWebView: ((EntryChapter) -> Unit)?,
): ReaderEntryChildTransitionLockedChild? {
    val lock = chapterLock(chapter.access, now = Clock.System.now().toEpochMilliseconds()) ?: return null
    return ReaderEntryChildTransitionLockedChild(
        name = chapter.name,
        lock = lock,
        onOpenInWebView = onOpenInWebView?.let { open -> { open(chapter) } },
    )
}

enum class ReaderEntryChildTransitionDestinationSlot {
    TOP,
    BOTTOM,
}

/** Presentation-only transition model shared by built-in entry viewers. */
data class ReaderEntryChildTransitionUiModel(
    val topLabel: String,
    val topChild: ReaderEntryChildTransitionItem?,
    val bottomLabel: String,
    val bottomChild: ReaderEntryChildTransitionItem?,
    val fallbackLabel: String,
    val missingChildCount: Int = 0,
    /** The children locked at their source between this one and the destination, which reading skips. */
    val skippedLockedCount: Int = 0,
    /** Shown in place of a destination when the next child is locked; null when there is none or it can be read. */
    val lockedNext: ReaderEntryChildTransitionLockedChild? = null,
    /** Names the group the destination opens, such as a new volume, when it isn't the current child's. */
    val destinationGroupTitle: String? = null,
    val destinationLoadState: ReaderEntryChildTransitionLoadState,
    val destinationSlot: ReaderEntryChildTransitionDestinationSlot,
    /** The entry is completed, so past its last child there is nothing more to wait for. */
    val entryCompleted: Boolean,
)

/**
 * Format-neutral boundary content for manga chapters, BOOK children, and episodes. It takes its colours from the
 * surrounding theme, so a reader that themes its pages with ReadingPaletteTheme gets a boundary matching them. After
 * the last child, Pon dozes above the note that there is no next one; when the next one is locked at its source, it is
 * named with what its lock says and a way to its page instead.
 */
@Composable
fun ReaderEntryChildTransition(
    model: ReaderEntryChildTransitionUiModel,
    onRetry: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    ContentOn(SurfaceContainer.Surface) {
        Column(
            modifier = modifier
                .widthIn(max = KatariTheme.sizes.readableWidth)
                .fillMaxWidth()
                .padding(vertical = KatariTheme.spacing.s),
            verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            model.topChild?.let { child ->
                TransitionChild(header = model.topLabel, child = child, prominent = false)
            } ?: NoChildNotification(text = model.fallbackLabel)
            if (model.destinationSlot == ReaderEntryChildTransitionDestinationSlot.TOP) {
                DestinationLoadStatus(state = model.destinationLoadState, onRetry = onRetry)
            }

            model.bottomChild?.let { child ->
                if (model.skippedLockedCount > 0) LockedSkipNotice(count = model.skippedLockedCount)
                if (model.missingChildCount > 0) ChildGapWarning(gapCount = model.missingChildCount)
                if (model.skippedLockedCount == 0 && model.missingChildCount == 0) {
                    MarkerLine(text = model.destinationGroupTitle)
                }
                TransitionChild(header = model.bottomLabel, child = child, prominent = true)
            } ?: model.lockedNext?.let { locked ->
                LockedChild(header = model.bottomLabel, child = locked)
            } ?: run {
                // Past the last child: Pon dozes until more comes, or is delighted at a completed entry read to its end
                if (model.destinationSlot == ReaderEntryChildTransitionDestinationSlot.BOTTOM) {
                    if (model.entryCompleted) Pon(PonFace.Delighted) else Pon(PonPose.Asleep, PonCut.SmallBust)
                }
                NoChildNotification(text = model.fallbackLabel)
            }

            if (model.destinationSlot == ReaderEntryChildTransitionDestinationSlot.BOTTOM) {
                DestinationLoadStatus(state = model.destinationLoadState, onRetry = onRetry)
            }
        }
    }
}

@Composable
private fun DestinationLoadStatus(
    state: ReaderEntryChildTransitionLoadState,
    onRetry: (() -> Unit)?,
) {
    when (state) {
        ReaderEntryChildTransitionLoadState.Idle -> Unit
        is ReaderEntryChildTransitionLoadState.Loading -> {
            Row(
                horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LoadingIndicator(modifier = Modifier.size(KatariTheme.sizes.icon))
                Text(state.message, role = TextRole.Body)
            }
        }
        is ReaderEntryChildTransitionLoadState.Failed -> ProblemCard(
            icon = MaterialSymbols.Rounded.Error,
            heading = stringResource(MR.strings.transition_chapter_failed),
            message = state.message,
            actions = listOfNotNull(
                state.onSignIn?.let {
                    ProblemAction(stringResource(MR.strings.action_sign_in), it, MaterialSymbols.Rounded.AccountCircle)
                },
                state.fix,
                onRetry?.let {
                    ProblemAction(stringResource(MR.strings.action_retry), it, MaterialSymbols.Rounded.Refresh)
                },
            ),
            modifier = Modifier.firstKeyTakesOffer(),
        )
    }
}

@Composable
private fun NoChildNotification(text: String) {
    OutlinedNoticeRow {
        Icon(MaterialSymbols.Rounded.Info, contentDescription = null, tone = ContentTone.Primary)
        Text(text = text, role = TextRole.Body)
    }
}

@Composable
private fun ChildGapWarning(gapCount: Int) {
    OutlinedNoticeRow {
        Pon(PonFace.Puzzled)
        Text(
            text = pluralStringResource(MR.plurals.missing_chapters_warning, count = gapCount, gapCount),
            role = TextRole.Body,
        )
    }
}

@Composable
private fun LockedSkipNotice(count: Int) {
    OutlinedNoticeRow {
        Icon(MaterialSymbols.Rounded.Lock, contentDescription = null, tone = ContentTone.Warning)
        Text(
            text = pluralStringResource(MR.plurals.locked_chapters_skipped, count = count, count),
            role = TextRole.Body,
        )
    }
}

@Composable
private fun LockedChild(header: String, child: ReaderEntryChildTransitionLockedChild) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = header,
                modifier = Modifier.padding(bottom = KatariTheme.spacing.xxs),
                role = TextRole.Label,
                tone = ContentTone.Secondary,
                textAlign = TextAlign.Center,
            )
            Text(
                text = child.name,
                role = TextRole.ScreenTitle,
                maxLines = 5,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Row(
                modifier = Modifier.padding(top = KatariTheme.spacing.xxs),
                horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = child.lock.icon,
                    contentDescription = null,
                    modifier = Modifier.size(KatariTheme.sizes.iconSmall),
                    tone = ContentTone.Warning,
                )
                Text(text = child.lock.state, role = TextRole.Body, tone = ContentTone.Warning)
            }
        }
        child.onOpenInWebView?.let {
            Button(
                label = stringResource(MR.strings.action_open_in_web_view),
                onClick = it,
                style = ButtonStyle.Tonal,
            )
        }
    }
}

/** An outline without a fill, so the notice sits on whatever background the reader gives its pages. */
@Composable
private fun OutlinedNotice(content: @Composable () -> Unit) {
    Card(style = CardStyle.Outlined, container = SurfaceContainer.None) { content() }
}

@Composable
private fun OutlinedNoticeRow(content: @Composable RowScope.() -> Unit) {
    OutlinedNotice {
        Row(
            modifier = Modifier.padding(horizontal = KatariTheme.spacing.l, vertical = KatariTheme.spacing.m),
            horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.l),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

@Composable
private fun TransitionChild(
    header: String,
    child: ReaderEntryChildTransitionItem,
    prominent: Boolean,
) {
    val iconSize = with(LocalDensity.current) {
        (if (prominent) KatariTheme.sizes.icon else KatariTheme.sizes.iconSmall).toSp()
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = header,
            modifier = Modifier.padding(bottom = KatariTheme.spacing.xxs),
            role = TextRole.Label,
            tone = ContentTone.Secondary,
            textAlign = TextAlign.Center,
        )
        Text(
            text = buildAnnotatedString {
                if (child.availableOffline) {
                    appendInlineContent(AVAILABLE_OFFLINE_ICON_ID)
                    append(' ')
                }
                append(child.name)
            },
            role = if (prominent) TextRole.ScreenTitle else TextRole.ItemTitle,
            maxLines = 5,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            inlineContent = mapOf(
                AVAILABLE_OFFLINE_ICON_ID to InlineTextContent(
                    Placeholder(
                        width = iconSize,
                        height = iconSize,
                        placeholderVerticalAlign = PlaceholderVerticalAlign.Center,
                    ),
                ) {
                    Icon(
                        imageVector = MaterialSymbols.RoundedFilled.CheckCircle,
                        contentDescription = stringResource(MR.strings.label_downloaded),
                    )
                },
            ),
        )
        child.details?.let {
            Text(
                text = it,
                modifier = Modifier.padding(top = KatariTheme.spacing.xxs),
                role = TextRole.Body,
                tone = ContentTone.Secondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private const val AVAILABLE_OFFLINE_ICON_ID = "available_offline"

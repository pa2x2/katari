package app.katari.entry.interactions.manga.media.immersive

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.control.Slider
import app.katari.presentation.kit.surface.OverlayPill
import app.katari.presentation.kit.surface.OverlayStyle
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun MangaImmersivePageScrubber(
    currentPageIndex: Int,
    pageCount: Int,
    onPageSelected: (Int) -> Unit,
    onScrubbingChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (pageCount <= 1) return

    val safeCurrentPageIndex = currentPageIndex.coerceIn(0, pageCount - 1)
    val interactionSource = remember { MutableInteractionSource() }
    val isDragging by interactionSource.collectIsDraggedAsState()
    val isPressed by interactionSource.collectIsPressedAsState()
    val isInteracting = isPressed || isDragging
    val latestOnPageSelected by rememberUpdatedState(onPageSelected)
    val latestOnScrubbingChange by rememberUpdatedState(onScrubbingChange)
    var targetPageIndex by remember(pageCount) { mutableIntStateOf(safeCurrentPageIndex) }
    var hasPendingSelection by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current

    LaunchedEffect(safeCurrentPageIndex) {
        if (!isInteracting) targetPageIndex = safeCurrentPageIndex
    }
    LaunchedEffect(isInteracting) {
        latestOnScrubbingChange(isInteracting)
    }
    LaunchedEffect(targetPageIndex, isInteracting) {
        if (isInteracting) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
    DisposableEffect(Unit) {
        onDispose { latestOnScrubbingChange(false) }
    }

    OverlayPill(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = KatariTheme.spacing.m),
        style = OverlayStyle.Scrim,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = KatariTheme.spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(contentAlignment = Alignment.CenterEnd, modifier = Modifier.clearAndSetSemantics {}) {
                Text(text = (targetPageIndex + 1).toString(), role = TextRole.Badge)
                // Not drawn: reserves the widest page number so the slider does not shift while scrubbing.
                Text(
                    text = pageCount.toString(),
                    modifier = Modifier.drawWithContent {},
                    role = TextRole.Badge,
                )
            }
            Slider(
                value = targetPageIndex,
                onValueChange = {
                    targetPageIndex = it
                    hasPendingSelection = true
                },
                contentDescription = stringResource(MR.strings.page),
                valueDescription = stringResource(MR.strings.position_of_count, targetPageIndex + 1, pageCount),
                valueRange = 0 until pageCount,
                onValueChangeFinished = {
                    if (hasPendingSelection) latestOnPageSelected(targetPageIndex)
                    hasPendingSelection = false
                },
                onMedia = true,
                interactionSource = interactionSource,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = KatariTheme.spacing.s),
            )
            Text(text = pageCount.toString(), modifier = Modifier.clearAndSetSemantics {}, role = TextRole.Badge)
        }
    }
}

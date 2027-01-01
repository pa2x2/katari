package app.katari.presentation.kit.button

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.katari.icons.custommaterialsymbols.CustomMaterialSymbols
import app.katari.icons.custommaterialsymbols.rounded.DownloadArrow
import app.katari.icons.custommaterialsymbols.rounded.DownloadCheck
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Close
import app.katari.icons.materialsymbols.rounded.Delete
import app.katari.icons.materialsymbols.rounded.Download
import app.katari.icons.materialsymbols.rounded.Error
import app.katari.icons.materialsymbols.rounded.Refresh
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.feedback.HoverTooltip
import app.katari.presentation.kit.focus.framedRipple
import app.katari.presentation.kit.material.IconButtonTokens
import app.katari.presentation.kit.menu.DropdownMenu
import app.katari.presentation.kit.menu.DropdownMenuDivider
import app.katari.presentation.kit.menu.DropdownMenuItem
import app.katari.presentation.kit.menu.DropdownMenuProblem
import app.katari.presentation.kit.pointer.clickTarget
import app.katari.presentation.kit.progress.SegmentedRing
import app.katari.presentation.kit.progress.drawSegmentedDisc
import app.katari.presentation.kit.progress.rememberProgressFill
import app.katari.presentation.kit.selection.secondaryClick
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.DimmedContent
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.LocalContentColor
import app.katari.presentation.kit.theme.color

enum class DownloadIndicatorState {
    NOT_DOWNLOADED,
    QUEUE,
    DOWNLOADING,
    DOWNLOADED,

    /** On this device for good, such as the person's own file: marked as downloaded, without a way to delete it. */
    KEPT,
    ERROR,

    /** Downloaded, but its files broke since: marked as failed, and downloaded again or deleted from its menu. */
    DAMAGED,
}

enum class DownloadIndicatorAction {
    START,
    START_NOW,
    RETRY,
    CANCEL,
    DELETE,
}

/** How many of a group's chapters are downloaded and how many failed to, out of all of them. */
@Immutable
data class DownloadedShare(val downloaded: Int, val total: Int, val failed: Int = 0) {
    val isPartial: Boolean get() = downloaded in 1 until total

    /** Whether some are neither downloaded nor failed. */
    internal val hasRest: Boolean get() = downloaded + failed < total
}

/**
 * What the menu of a failed download calls its actions, and that of a damaged one [downloadAgain]; [failedShare] says
 * how many of a group failed.
 */
@Immutable
class DownloadFailureTexts(
    val retry: String,
    val cancel: String,
    val downloadRest: String,
    val downloadAgain: String,
    val failedShare: @Composable (DownloadedShare) -> String,
)

/** A menu entry an indicator offers besides its own download actions. */
@Immutable
class DownloadIndicatorMenuItem(
    val text: String,
    val icon: ImageVector,
    val onClick: () -> Unit,
)

/**
 * The download state of a chapter or group of chapters as an icon button: tap to download, follow progress, cancel or
 * delete. A long press or a right-click opens its menu, with [notDownloadedMenuItems] or [menuItems] beside its own
 * actions, such as downloading on another device. A failed download's menu starts with why it failed
 * ([failureReasonProvider]), which a mouse over the icon shows too.
 *
 * A group of chapters gives [downloadedShareProvider], and its ring is a [SegmentedRing] in every state: one piece per
 * chapter, the downloaded ones lit, failed ones in the error colour, and the one downloading filling its own wavy
 * piece, while a queued group's pieces stay smooth. The glyph inside tells what a tap does, as a single chapter's does.
 * A group with some chapters downloaded can delete them from its menu. What stays on the device for good shows as
 * downloaded and only opens a menu for [menuItems].
 *
 * [downloadProgressProvider] gives 0–100 for the chapter being downloaded, and a single chapter shows a spinner at 0.
 * A group gives the sum over its chapters being downloaded.
 */
@Composable
fun DownloadIndicator(
    enabled: Boolean,
    downloadStateProvider: () -> DownloadIndicatorState,
    downloadProgressProvider: () -> Int,
    startContentDescription: String,
    errorContentDescription: String,
    queuedContentDescription: String,
    downloadingContentDescription: String,
    downloadedContentDescription: String,
    partlyDownloadedContentDescription: @Composable (DownloadedShare) -> String,
    startNowText: String,
    cancelText: String,
    deleteText: String,
    deleteDownloadedText: String,
    failureTexts: DownloadFailureTexts,
    onClick: (DownloadIndicatorAction) -> Unit,
    modifier: Modifier = Modifier,
    downloadedShareProvider: () -> DownloadedShare? = { null },
    failureReasonProvider: () -> String? = { null },
    menuItems: List<DownloadIndicatorMenuItem> = emptyList(),
    notDownloadedMenuItems: List<DownloadIndicatorMenuItem> = emptyList(),
) {
    Box(modifier = modifier) {
        DimmedContent(!enabled) {
            DownloadIndicatorContent(
                enabled = enabled,
                downloadState = downloadStateProvider(),
                downloadedShare = downloadedShareProvider(),
                downloadProgressProvider = downloadProgressProvider,
                startContentDescription = startContentDescription,
                errorContentDescription = errorContentDescription,
                queuedContentDescription = queuedContentDescription,
                downloadingContentDescription = downloadingContentDescription,
                downloadedContentDescription = downloadedContentDescription,
                partlyDownloadedContentDescription = partlyDownloadedContentDescription,
                startNowText = startNowText,
                cancelText = cancelText,
                deleteText = deleteText,
                deleteDownloadedText = deleteDownloadedText,
                failureTexts = failureTexts,
                failureReasonProvider = failureReasonProvider,
                menuItems = menuItems,
                notDownloadedMenuItems = notDownloadedMenuItems,
                onClick = onClick,
            )
        }
    }
}

@Composable
private fun DownloadIndicatorContent(
    enabled: Boolean,
    downloadState: DownloadIndicatorState,
    downloadedShare: DownloadedShare?,
    downloadProgressProvider: () -> Int,
    startContentDescription: String,
    errorContentDescription: String,
    queuedContentDescription: String,
    downloadingContentDescription: String,
    downloadedContentDescription: String,
    partlyDownloadedContentDescription: @Composable (DownloadedShare) -> String,
    startNowText: String,
    cancelText: String,
    deleteText: String,
    deleteDownloadedText: String,
    failureTexts: DownloadFailureTexts,
    failureReasonProvider: () -> String?,
    menuItems: List<DownloadIndicatorMenuItem>,
    notDownloadedMenuItems: List<DownloadIndicatorMenuItem>,
    onClick: (DownloadIndicatorAction) -> Unit,
) {
    when (downloadState) {
        DownloadIndicatorState.NOT_DOWNLOADED -> NotDownloadedIndicator(
            enabled = enabled,
            downloadedShare = downloadedShare,
            contentDescription = if (downloadedShare?.isPartial == true) {
                partlyDownloadedContentDescription(downloadedShare)
            } else {
                startContentDescription
            },
            startNowText = startNowText,
            deleteDownloadedText = deleteDownloadedText,
            menuItems = notDownloadedMenuItems,
            onClick = onClick,
        )
        DownloadIndicatorState.QUEUE,
        DownloadIndicatorState.DOWNLOADING,
        -> DownloadingIndicator(
            enabled = enabled,
            downloadState = downloadState,
            downloadedShare = downloadedShare,
            downloadProgressProvider = downloadProgressProvider,
            queuedContentDescription = queuedContentDescription,
            downloadingContentDescription = downloadingContentDescription,
            startNowText = startNowText,
            cancelText = cancelText,
            menuItems = menuItems,
            onClick = onClick,
        )
        DownloadIndicatorState.DOWNLOADED, DownloadIndicatorState.KEPT -> DownloadedIndicator(
            enabled = enabled,
            chapters = downloadedShare?.total ?: 1,
            deleteText = deleteText.takeIf { downloadState == DownloadIndicatorState.DOWNLOADED },
            downloadedContentDescription = downloadedContentDescription,
            menuItems = menuItems,
            onClick = onClick,
        )
        DownloadIndicatorState.ERROR -> ErrorIndicator(
            enabled = enabled,
            downloadedShare = downloadedShare,
            errorContentDescription = errorContentDescription,
            texts = failureTexts,
            reason = failureReasonProvider(),
            menuItems = notDownloadedMenuItems,
            onClick = onClick,
        )
        DownloadIndicatorState.DAMAGED -> ErrorIndicator(
            enabled = enabled,
            downloadedShare = downloadedShare,
            errorContentDescription = errorContentDescription,
            texts = failureTexts,
            reason = failureReasonProvider(),
            menuItems = notDownloadedMenuItems,
            onClick = onClick,
            damagedDeleteText = deleteText,
        )
    }
}

@Composable
private fun NotDownloadedIndicator(
    enabled: Boolean,
    downloadedShare: DownloadedShare?,
    contentDescription: String,
    startNowText: String,
    deleteDownloadedText: String,
    menuItems: List<DownloadIndicatorMenuItem>,
    onClick: (DownloadIndicatorAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    var isMenuExpanded by remember { mutableStateOf(false) }
    val canDeleteDownloaded = (downloadedShare?.downloaded ?: 0) > 0
    Box(
        modifier = modifier
            .size(IconButtonTokens.StateLayerSize)
            .secondaryClick(enabled) { isMenuExpanded = true }
            .commonClickable(
                enabled = enabled,
                hapticFeedback = LocalHapticFeedback.current,
                // Without other choices a long press starts the download right away, as it always did.
                onLongClick = {
                    if (menuItems.isEmpty() && !canDeleteDownloaded) {
                        onClick(DownloadIndicatorAction.START_NOW)
                    } else {
                        isMenuExpanded = true
                    }
                },
                onClick = { onClick(DownloadIndicatorAction.START) },
            ),
        contentAlignment = Alignment.Center,
    ) {
        SegmentedRing(
            total = downloadedShare?.total ?: 1,
            done = downloadedShare?.downloaded?.toFloat() ?: 0f,
            modifier = Modifier.size(IndicatorSize),
        )
        Icon(
            imageVector = CustomMaterialSymbols.Rounded.DownloadArrow,
            contentDescription = contentDescription,
            modifier = Modifier.size(IndicatorSize),
            tone = ContentTone.Secondary,
        )
        DropdownMenu(expanded = isMenuExpanded, onDismissRequest = { isMenuExpanded = false }) {
            DropdownMenuItem(
                label = startNowText,
                onClick = {
                    onClick(DownloadIndicatorAction.START_NOW)
                    isMenuExpanded = false
                },
                icon = MaterialSymbols.Rounded.Download,
            )
            MenuItems(menuItems, onDismiss = { isMenuExpanded = false })
            if (canDeleteDownloaded) {
                DropdownMenuItem(
                    label = deleteDownloadedText,
                    onClick = {
                        onClick(DownloadIndicatorAction.DELETE)
                        isMenuExpanded = false
                    },
                    icon = MaterialSymbols.Rounded.Delete,
                )
            }
        }
    }
}

@Composable
private fun MenuItems(items: List<DownloadIndicatorMenuItem>, onDismiss: () -> Unit) {
    items.forEach { item ->
        DropdownMenuItem(
            label = item.text,
            onClick = {
                item.onClick()
                onDismiss()
            },
            icon = item.icon,
        )
    }
}

@Composable
private fun DownloadingIndicator(
    enabled: Boolean,
    downloadState: DownloadIndicatorState,
    downloadedShare: DownloadedShare?,
    downloadProgressProvider: () -> Int,
    queuedContentDescription: String,
    downloadingContentDescription: String,
    startNowText: String,
    cancelText: String,
    menuItems: List<DownloadIndicatorMenuItem>,
    onClick: (DownloadIndicatorAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    var isMenuExpanded by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .size(IconButtonTokens.StateLayerSize)
            .secondaryClick(enabled) { isMenuExpanded = true }
            .commonClickable(
                enabled = enabled,
                hapticFeedback = LocalHapticFeedback.current,
                onLongClick = { onClick(DownloadIndicatorAction.CANCEL) },
                onClick = { isMenuExpanded = true },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (downloadedShare == null) {
            ChapterProgressRing(downloadState, downloadProgressProvider())
        } else {
            // The downloaded chapters and the progress are eased as one sum: when a chapter finishes, its count goes up
            // as its progress drops out, and easing the progress alone would count the chapter twice until it settled.
            val done by rememberProgressFill { downloadedShare.downloaded + downloadProgressProvider() / 100f }
            SegmentedRing(
                total = downloadedShare.total,
                done = done,
                failed = downloadedShare.failed,
                wavelength = IndicatorWavelength.takeIf { downloadState == DownloadIndicatorState.DOWNLOADING },
                modifier = Modifier.size(IndicatorSize),
            )
        }
        DropdownMenu(expanded = isMenuExpanded, onDismissRequest = { isMenuExpanded = false }) {
            DropdownMenuItem(
                label = startNowText,
                onClick = {
                    onClick(DownloadIndicatorAction.START_NOW)
                    isMenuExpanded = false
                },
                icon = MaterialSymbols.Rounded.Download,
            )
            DropdownMenuItem(
                label = cancelText,
                onClick = {
                    onClick(DownloadIndicatorAction.CANCEL)
                    isMenuExpanded = false
                },
                icon = MaterialSymbols.Rounded.Close,
            )
            MenuItems(menuItems, onDismiss = { isMenuExpanded = false })
        }
        Icon(
            imageVector = CustomMaterialSymbols.Rounded.DownloadArrow,
            contentDescription = if (downloadState == DownloadIndicatorState.QUEUE) {
                queuedContentDescription
            } else {
                downloadingContentDescription
            },
            modifier = Modifier.size(IndicatorSize),
            tone = ContentTone.Secondary,
        )
    }
}

/**
 * A single chapter's continuous ring, wavy only while the chapter downloads so a queued one reads as waiting. Like the
 * download queue's bar, the wave travels until progress is known, then stands still while the ring fills.
 */
@Composable
private fun ChapterProgressRing(downloadState: DownloadIndicatorState, downloadProgress: Int) {
    val color = ContentTone.Secondary.color()
    val stroke = Stroke(width = with(LocalDensity.current) { IndicatorStrokeWidth.toPx() }, cap = StrokeCap.Round)
    if (downloadProgress == 0) {
        CircularWavyProgressIndicator(
            modifier = WavyIndicatorModifier,
            color = color,
            trackColor = Color.Transparent,
            stroke = stroke,
            trackStroke = stroke,
            amplitude = if (downloadState == DownloadIndicatorState.DOWNLOADING) INDICATOR_AMPLITUDE else 0f,
            wavelength = IndicatorWavelength,
        )
    } else {
        val fill = rememberProgressFill { downloadProgress / 100f }
        CircularWavyProgressIndicator(
            progress = { fill.value },
            modifier = WavyIndicatorModifier,
            color = color,
            trackColor = color.copy(alpha = TRACK_ALPHA),
            stroke = stroke,
            trackStroke = stroke,
            amplitude = {
                if (downloadState == DownloadIndicatorState.DOWNLOADING) {
                    WavyProgressIndicatorDefaults.indicatorAmplitude(it) * INDICATOR_AMPLITUDE
                } else {
                    0f
                }
            },
            wavelength = IndicatorWavelength,
            waveSpeed = KatariTheme.sizes.none,
        )
    }
}

/**
 * A check on a solid disc, for a single chapter and a group alike, with a group's rim cut into its [chapters], so that
 * it reads as the same mark in pieces rather than as a different icon.
 */
@Composable
private fun DownloadedIndicator(
    enabled: Boolean,
    chapters: Int,
    deleteText: String?,
    downloadedContentDescription: String,
    menuItems: List<DownloadIndicatorMenuItem>,
    onClick: (DownloadIndicatorAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    var isMenuExpanded by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .size(IconButtonTokens.StateLayerSize)
            .then(
                if (deleteText == null && menuItems.isEmpty()) {
                    Modifier
                } else {
                    Modifier
                        .secondaryClick(enabled) { isMenuExpanded = true }
                        .commonClickable(
                            enabled = enabled,
                            hapticFeedback = LocalHapticFeedback.current,
                            onLongClick = { isMenuExpanded = true },
                            onClick = { isMenuExpanded = true },
                        )
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        val fill = ContentTone.Secondary.color()
        Canvas(modifier = Modifier.size(IndicatorSize)) {
            drawSegmentedDisc(chapters, fill)
        }
        CompositionLocalProvider(LocalContentColor provides KatariTheme.colors.surface) {
            Icon(
                imageVector = CustomMaterialSymbols.Rounded.DownloadCheck,
                contentDescription = downloadedContentDescription,
                modifier = Modifier.size(IndicatorSize),
            )
        }
        DropdownMenu(expanded = isMenuExpanded, onDismissRequest = { isMenuExpanded = false }) {
            MenuItems(menuItems, onDismiss = { isMenuExpanded = false })
            if (deleteText != null) {
                DropdownMenuItem(
                    label = deleteText,
                    onClick = {
                        onClick(DownloadIndicatorAction.DELETE)
                        isMenuExpanded = false
                    },
                    icon = MaterialSymbols.Rounded.Delete,
                )
            }
        }
    }
}

@Composable
private fun ErrorIndicator(
    enabled: Boolean,
    downloadedShare: DownloadedShare?,
    errorContentDescription: String,
    texts: DownloadFailureTexts,
    reason: String?,
    menuItems: List<DownloadIndicatorMenuItem>,
    onClick: (DownloadIndicatorAction) -> Unit,
    modifier: Modifier = Modifier,
    /** What deleting a damaged download is called; null for one that failed, which is cancelled instead. */
    damagedDeleteText: String? = null,
) {
    var isMenuExpanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        HoverTooltip(reason) {
            Box(
                modifier = Modifier
                    .size(IconButtonTokens.StateLayerSize)
                    .secondaryClick(enabled) { isMenuExpanded = true }
                    .commonClickable(
                        enabled = enabled,
                        hapticFeedback = LocalHapticFeedback.current,
                        onLongClick = { isMenuExpanded = true },
                        onClick = { isMenuExpanded = true },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                ErrorMark(downloadedShare, errorContentDescription)
            }
        }
        DropdownMenu(expanded = isMenuExpanded, onDismissRequest = { isMenuExpanded = false }) {
            if (reason != null) {
                DropdownMenuProblem(reason, title = downloadedShare?.let { texts.failedShare(it) })
                DropdownMenuDivider()
            }
            DropdownMenuItem(
                label = if (damagedDeleteText == null) texts.retry else texts.downloadAgain,
                onClick = {
                    onClick(DownloadIndicatorAction.RETRY)
                    isMenuExpanded = false
                },
                icon = MaterialSymbols.Rounded.Refresh,
            )
            DropdownMenuItem(
                label = damagedDeleteText ?: texts.cancel,
                onClick = {
                    onClick(
                        if (damagedDeleteText == null) {
                            DownloadIndicatorAction.CANCEL
                        } else {
                            DownloadIndicatorAction.DELETE
                        },
                    )
                    isMenuExpanded = false
                },
                icon = if (damagedDeleteText == null) {
                    MaterialSymbols.Rounded.Close
                } else {
                    MaterialSymbols.Rounded.Delete
                },
            )
            if (downloadedShare?.hasRest == true) {
                DropdownMenuItem(
                    label = texts.downloadRest,
                    onClick = {
                        onClick(DownloadIndicatorAction.START)
                        isMenuExpanded = false
                    },
                    icon = MaterialSymbols.Rounded.Download,
                )
            }
            MenuItems(menuItems, onDismiss = { isMenuExpanded = false })
        }
    }
}

@Composable
private fun ErrorMark(downloadedShare: DownloadedShare?, contentDescription: String) {
    if (downloadedShare == null) {
        Icon(
            imageVector = MaterialSymbols.Rounded.Error,
            contentDescription = contentDescription,
            modifier = Modifier.size(IndicatorSize),
            tone = ContentTone.Error,
        )
    } else {
        SegmentedRing(
            total = downloadedShare.total,
            done = downloadedShare.downloaded.toFloat(),
            failed = downloadedShare.failed,
            modifier = Modifier.size(IndicatorSize),
        )
        Icon(
            imageVector = CustomMaterialSymbols.Rounded.DownloadArrow,
            contentDescription = contentDescription,
            modifier = Modifier.size(IndicatorSize),
            tone = ContentTone.Secondary,
        )
    }
}

@Composable
private fun Modifier.commonClickable(
    enabled: Boolean,
    hapticFeedback: HapticFeedback,
    onLongClick: () -> Unit,
    onClick: () -> Unit,
) = clickTarget(enabled).combinedClickable(
    enabled = enabled,
    onLongClick = {
        onLongClick()
        hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
    },
    onClick = onClick,
    role = Role.Button,
    interactionSource = null,
    indication = framedRipple(
        bounded = false,
        radius = IconButtonTokens.StateLayerSize / 2,
    ),
)

private val IndicatorSize = 26.dp
private val IndicatorStrokeWidth = 2.dp
private val WavyIndicatorPadding = 1.dp
private val IndicatorWavelength = 7.dp
private const val INDICATOR_AMPLITUDE = 0.6f
private const val TRACK_ALPHA = 0.25f

private val WavyIndicatorModifier = Modifier
    .size(IndicatorSize)
    .padding(WavyIndicatorPadding)

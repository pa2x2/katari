package app.katari.entry.interactions.book.document.reader.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.style.TextOverflow
import app.katari.entry.interactions.book.document.reader.BookDocumentReaderState
import app.katari.entry.interactions.book.document.reader.vertical.LocalBookDocumentVerticalText
import app.katari.entry.interactions.reader.settings.BookDocumentReadingMode
import app.katari.entry.interactions.reader.tools.BookReaderTool
import app.katari.entry.viewer.chrome.ui.bars.ReaderChromeBottomBar
import app.katari.entry.viewer.chrome.ui.position.ReaderPageNavigatorType
import app.katari.entry.viewer.chrome.ui.position.ReaderPositionNavigator
import app.katari.entry.viewer.chrome.ui.position.ReaderReturnPositionBar
import app.katari.entry.viewer.chrome.ui.position.navigatorRunsRightToLeft
import app.katari.entry.viewer.chrome.ui.tools.ViewerToolItem
import app.katari.entry.viewer.chrome.ui.tools.ViewerToolsState
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.surface.OverlayPanel
import app.katari.presentation.kit.surface.Pill
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.roundToInt
import tachiyomi.presentation.core.i18n.stringResource as sharedStringResource

/**
 * The reader's bottom panel: the slider, with a local preview draft committed only on release or explicit input, over
 * the row of its [tools] placed there. In a chapter of several sections the slider covers only the current one, which a
 * label above its thumb names.
 */
@Composable
internal fun BookDocumentSeekControls(
    seekState: BookDocumentSeekState,
    state: BookDocumentReaderState,
    mode: BookDocumentReadingMode,
    jumpHistory: BookDocumentJumpHistory,
    onNavigate: (BookDocumentNavigationTarget) -> Unit,
    onReturn: () -> Unit,
    tools: ViewerToolsState<BookReaderTool>,
    toolItems: List<ViewerToolItem<BookReaderTool>>,
) {
    val snapshot = seekState.snapshot?.takeIf { it.paged == (mode != BookDocumentReadingMode.SCROLL) }
    if (snapshot == null) {
        // The tools stay while there is no position to seek, such as before the chapter is laid out
        ReaderChromeBottomBar(tools, toolItems)
        return
    }
    var draft by remember(snapshot.section.key, snapshot.pagePositions, mode) { mutableStateOf<Float?>(null) }
    var inputVisible by remember(snapshot.section.key, snapshot.pagePositions, mode) { mutableStateOf(false) }
    var track by remember { mutableStateOf<ClosedFloatingPointRange<Float>?>(null) }
    val sections = state.loadedSections[snapshot.section.owner.id]?.sections.orEmpty()
    val sectionIndex = sections.indexOfFirst { it.key == snapshot.section.key }
    val previous = state.sectionStep(snapshot.section, forward = false)
    val next = state.sectionStep(snapshot.section, forward = true)
    val steps = !state.singleTitle || sections.size > 1
    val sectionTitle = if (sections.size > 1) {
        stringResource(MR.strings.book_navigation_section, sectionIndex + 1, sections.size)
    } else {
        null
    }
    val commit: (Float) -> Unit = { value ->
        seekState.beginSeek(value)
        draft = null
        inputVisible = false
        onNavigate(snapshot.targetAt(value))
    }
    val value = draft ?: seekState.pendingValue ?: snapshot.value
    // Vertical text reads right to left whether it turns pages or scrolls its columns sideways
    val rtl = navigatorRunsRightToLeft(
        when {
            LocalBookDocumentVerticalText.current != null -> true
            mode.isHorizontallyPaged -> mode == BookDocumentReadingMode.PAGED_RTL
            else -> null
        },
    )
    val navigator = @Composable {
        ReaderPositionNavigator(
            type = if (rtl) ReaderPageNavigatorType.HORIZONTAL_RTL else ReaderPageNavigatorType.HORIZONTAL_LTR,
            onNextSection = {
                next?.let(onNavigate)
                Unit
            }.takeIf { steps },
            nextSectionEnabled = next != null,
            onPreviousSection = {
                previous?.let(onNavigate)
                Unit
            }.takeIf { steps },
            previousSectionEnabled = previous != null,
            value = value,
            valueRange = snapshot.range,
            steps = if (snapshot.paged) (snapshot.pagePositions.size - 2).coerceAtLeast(0) else 0,
            formatValue = { if (snapshot.paged) it.roundToInt().toString() else "${it.roundToInt()}%" },
            endLabel = if (snapshot.paged) snapshot.pagePositions.size.toString() else "100%",
            contentDescription = if (snapshot.paged) {
                stringResource(MR.strings.page)
            } else {
                stringResource(MR.strings.percentage)
            },
            describeValue = {
                if (snapshot.paged) {
                    stringResource(MR.strings.position_of_count, it.roundToInt(), snapshot.pagePositions.size)
                } else {
                    stringResource(MR.strings.percent, it.roundToInt())
                }
            },
            onValueChange = { draft = it },
            onValueChangeFinished = commit,
            onValueChangeCancelled = { draft = null },
            previousSectionDescription = if (sectionIndex > 0) {
                stringResource(MR.strings.book_navigation_previous_section)
            } else {
                sharedStringResource(MR.strings.action_previous_chapter)
            },
            nextSectionDescription = if (sectionIndex < sections.lastIndex) {
                stringResource(MR.strings.book_navigation_next_section)
            } else {
                sharedStringResource(MR.strings.action_next_chapter)
            },
            showSinglePageLabel = true,
            hapticFeedbackEnabled = snapshot.paged,
            onPositionClick = { inputVisible = true },
            sliderModifier = Modifier.onPlaced { coordinates ->
                val left = coordinates.positionInRoot().x
                track = left..(left + coordinates.size.width)
            },
        )
    }
    val overlays: @Composable () -> Unit = {
        if (jumpHistory.returnTarget != null) {
            ReaderReturnPositionBar(onReturn = onReturn, onDismiss = jumpHistory::dismiss)
        }
        draft?.let { value ->
            OverlayPanel(
                modifier = Modifier
                    .widthIn(max = KatariTheme.sizes.readableWidth)
                    .padding(horizontal = KatariTheme.spacing.xl, vertical = KatariTheme.spacing.xs),
            ) {
                Text(
                    text = snapshot.previewAt(value),
                    modifier = Modifier.padding(KatariTheme.spacing.m),
                    role = TextRole.Body,
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 2,
                )
            }
        }
    }
    val range = snapshot.range
    val fraction = if (range.endInclusive > range.start) {
        ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
    } else {
        0f
    }
    ReaderChromeBottomBar(
        tools = tools,
        toolItems = toolItems,
        attached = {
            // One child of the panel's spaced column, so no gap opens above the label while there are no overlays
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                overlays()
                sectionTitle?.let { ThumbLabel(it, if (rtl) 1f - fraction else fraction, track) }
            }
        },
        position = navigator,
    )
    if (inputVisible) {
        BookDocumentPositionDialog(snapshot, onGo = commit, onDismiss = { inputVisible = false })
    }
}

/** [text] centred over the slider's thumb, [fraction] of the way along [track] (window x), kept within the row. */
@Composable
private fun ThumbLabel(text: String, fraction: Float, track: ClosedFloatingPointRange<Float>?) {
    var left by remember { mutableFloatStateOf(0f) }
    Layout(
        content = {
            Pill(text = text, container = SurfaceContainer.Chrome)
        },
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = KatariTheme.spacing.xs)
            .onPlaced { left = it.positionInRoot().x },
    ) { measurables, constraints ->
        val label = measurables.single().measure(constraints.copy(minWidth = 0))
        val centre = track?.let { it.start + (it.endInclusive - it.start) * fraction - left }
            ?: (constraints.maxWidth / 2f)
        val x = (centre - label.width / 2f).roundToInt()
            .coerceIn(0, (constraints.maxWidth - label.width).coerceAtLeast(0))
        layout(constraints.maxWidth, label.height) { label.place(x, 0) }
    }
}

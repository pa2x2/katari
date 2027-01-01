package eu.kanade.presentation.more.stats.recap.story

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import app.katari.core.platform.power.ScreenIdleInhibitor
import app.katari.entry.viewer.chrome.ui.window.KeepScreenAwake
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.FormatListBulleted
import app.katari.icons.materialsymbols.rounded.Explicit
import app.katari.icons.materialsymbols.rounded.VisibilityOff
import app.katari.presentation.kit.focus.usesScreenReader
import app.katari.presentation.kit.layout.plus
import app.katari.presentation.kit.menu.CheckMenuItem
import app.katari.presentation.kit.menu.DropdownMenu
import app.katari.presentation.kit.menu.DropdownMenuItem
import app.katari.presentation.kit.navigation.FullWindowContent
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.StoryPalette
import app.katari.presentation.kit.theme.StoryTheme
import app.katari.presentation.kit.window.currentWindowLayout
import eu.kanade.presentation.more.stats.recap.StoryMetrics
import eu.kanade.presentation.more.stats.recap.components.LocalRecapBookColors
import eu.kanade.tachiyomi.ui.stats.recap.RecapListedTitle
import eu.kanade.tachiyomi.ui.stats.recap.story.StatisticsRecapPage
import eu.kanade.tachiyomi.ui.stats.recap.story.StatisticsRecapStory
import kotlinx.coroutines.flow.first
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.roundToInt

/**
 * Plays a recap story: each page enters, stays for as long as there is something to read and moves on by itself, except
 * the year's opening page, which waits for a press. Pressing the left third goes back, elsewhere forward; holding
 * pauses, and holding or right-clicking a title offers to hide it; dragging down closes. [RecapStoryKeys] also turn
 * and pause. The story stops on its last page, the summary card. For a screen reader no page moves on, as it reads for
 * longer than a page stays, and buttons turn them. The screen stays awake while the story moves on by itself, and may
 * turn off as usual where it waits or has ended.
 *
 * @param palettes the colours of each of the story's pages.
 * @param bookColors the colours of the books drawn for titles, as ARGB by entry id.
 * @param title how the period reads above the story and on its pages, such as "2026".
 * @param footer the line at the foot of every page.
 * @param onShare receives the current page as a 1080 by 1920 image; null where the platform can't share, which hides
 *   sharing.
 */
@Composable
internal fun RecapStoryPlayer(
    story: StatisticsRecapStory,
    palettes: List<StoryPalette>,
    bookColors: Map<Long, Int>,
    title: String,
    footer: String,
    includeNsfw: Boolean,
    titles: List<RecapListedTitle>,
    screenIdleInhibitor: ScreenIdleInhibitor,
    onIncludeNsfwChange: (Boolean) -> Unit,
    onHide: (Long) -> Unit,
    onShowAgain: (Long) -> Unit,
    onShare: (suspend (ImageBitmap) -> Unit)?,
    onClose: () -> Unit,
) {
    val pages = story.pages
    val visits = rememberRecapVisits(story.period)
    val visit = visits.current
    val index = visit.index.coerceAtMost(pages.lastIndex)
    val screenReader = usesScreenReader()
    val isOpening = pages[index] is StatisticsRecapPage.Opening
    val waitsForPress = isOpening || screenReader
    val movesOnByItself = !waitsForPress && index < pages.lastIndex

    var holding by remember { mutableStateOf(false) }
    // Paused by its key, until that or a turned page plays on
    var stopped by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var titlesOpen by remember { mutableStateOf(false) }
    var hideOffer by remember { mutableStateOf<Pair<Long, Offset>?>(null) }
    var sharing by remember { mutableStateOf(false) }
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val paused by rememberUpdatedState(
        holding || stopped || menuOpen || titlesOpen || hideOffer != null || sharing ||
            !lifecycleState.isAtLeast(Lifecycle.State.RESUMED),
    )

    fun turnTo(target: Int) {
        if (target !in 0..pages.lastIndex) return
        stopped = false
        visits.turnTo(target)
    }

    // From the page open by now, which a story moving on by itself may not have drawn yet
    fun turn(by: Int) = turnTo(visits.current.index.coerceAtMost(pages.lastIndex) + by)

    LaunchedEffect(visit) {
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            if (!paused) visit.clock.advance(now - last)
            last = now
        }
    }

    LaunchedEffect(visit, movesOnByItself, pages.lastIndex) {
        if (!movesOnByItself) return@LaunchedEffect
        snapshotFlow { visit.clock.progress >= 1f }.first { it }
        turn(1)
    }

    KeepScreenAwake(
        active = movesOnByItself && !paused,
        reason = stringResource(MR.strings.statistics_recap_keeps_screen_awake),
        inhibitor = screenIdleInhibitor,
    )

    RecapStoryKeys(
        canGoBack = index > 0,
        canGoForward = index < pages.lastIndex,
        onTurn = ::turn,
        onPlayPause = { if (waitsForPress) turn(1) else stopped = !stopped },
    )

    // The controls change colour with the page under them, half way through its turn
    val shownIndex by remember(visits, pages.lastIndex) {
        derivedStateOf {
            val shown = visits.leaving?.takeIf { visits.current.clock.turned < 0.5f } ?: visits.current
            shown.index.coerceAtMost(pages.lastIndex)
        }
    }
    val palette = palettes[shownIndex]
    RecapSystemBars(isDeep = palette.isDeep)

    FullWindowContent(Modifier.fillMaxSize()) {
        val window = currentWindowLayout()
        val isShort = window.isShort
        val isBook = window.isRecapBook
        val insets = WindowInsets.systemBars.union(WindowInsets.displayCutout).asPaddingValues()
        val progressRoom = if (pages.size > 1) StoryMetrics.progressRoom else 0.dp
        CompositionLocalProvider(LocalRecapBookColors provides bookColors) {
            RecapStoryPages(
                visits = visits,
                pages = pages,
                palettes = palettes,
                periodTitle = title,
                footer = footer,
                isBook = isBook,
                // A low window and an open book have room for the controls in their corners.
                around = insets + if (isShort || isBook) {
                    PaddingValues(top = progressRoom)
                } else {
                    PaddingValues(
                        top = progressRoom + StoryMetrics.topBarHeight,
                        bottom = StoryMetrics.controlsHeight,
                    )
                },
            )
            if (sharing && onShare != null) {
                RecapShareImage(pages[index], palettes[index], title, footer) { image ->
                    try {
                        onShare(image)
                    } finally {
                        sharing = false
                    }
                }
            }
        }
        StoryTheme(palette) {
            RecapStoryGestures(
                visits = visits,
                onTurn = ::turn,
                onHoldingChange = { holding = it },
                onOfferToHide = { entryId, at -> hideOffer = entryId to at },
                onClose = onClose,
                modifier = Modifier.fillMaxSize(),
            )
            HideTitleMenu(
                offer = hideOffer,
                onHide = { entryId ->
                    hideOffer = null
                    onHide(entryId)
                },
                onDismiss = { hideOffer = null },
            )
            Column(Modifier.fillMaxSize().padding(insets)) {
                if (pages.size > 1) {
                    RecapProgressBars(
                        count = pages.size,
                        index = index,
                        progress = { if (isOpening) 0f else visit.clock.progress },
                        palette = palette,
                        modifier = Modifier.padding(
                            horizontal = KatariTheme.spacing.m,
                            vertical = KatariTheme.spacing.s,
                        ),
                    )
                }
                RecapTopBar(
                    title = title.takeUnless { isShort },
                    pageButtons = {
                        if (stopped) RecapPlayButton(onClick = { stopped = false })
                        if (screenReader) {
                            RecapTurnButtons(
                                canGoBack = index > 0,
                                canGoForward = index < pages.lastIndex,
                                onTurn = ::turn,
                            )
                        }
                    },
                    onMore = { menuOpen = true },
                    onClose = onClose,
                    moreMenu = {
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }, wide = true) {
                            CheckMenuItem(
                                label = stringResource(MR.strings.statistics_recap_include_nsfw),
                                checked = includeNsfw,
                                onCheckedChange = onIncludeNsfwChange,
                                icon = MaterialSymbols.Rounded.Explicit,
                            )
                            DropdownMenuItem(
                                label = stringResource(MR.strings.statistics_recap_titles),
                                onClick = { titlesOpen = true },
                                icon = MaterialSymbols.AutoMirroredRounded.FormatListBulleted,
                            )
                        }
                    },
                )
                Spacer(Modifier.weight(1f))
                RecapBottomBar(
                    palette = palette,
                    isLastPage = index == pages.lastIndex,
                    isShort = isShort,
                    isBook = isBook,
                    canReplay = pages.size > 1,
                    onShare = if (onShare != null) ({ sharing = true }) else null,
                    onReplay = { turnTo(0) },
                )
            }
            if (titlesOpen) {
                RecapTitlesDialog(
                    titles = titles,
                    onShownChange = { entryId, shown -> if (shown) onShowAgain(entryId) else onHide(entryId) },
                    onDismiss = { titlesOpen = false },
                )
            }
        }
    }
}

/** What a press, a hold or a drag does anywhere on a story's page. */
@Composable
private fun RecapStoryGestures(
    visits: RecapVisits,
    onTurn: (by: Int) -> Unit,
    onHoldingChange: (Boolean) -> Unit,
    onOfferToHide: (entryId: Long, at: Offset) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var area by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val currentOnTurn by rememberUpdatedState(onTurn)

    fun offerToHide(at: Offset) {
        val root = area?.localToRoot(at) ?: return
        visits.current.targets.entryAt(root)?.let { onOfferToHide(it, at) }
    }

    Spacer(
        modifier
            .onGloballyPositioned { area = it }
            .pointerInput(onClose) {
                var dragged = 0f
                detectVerticalDragGestures(
                    onDragStart = { dragged = 0f },
                    onDragEnd = { if (dragged > StoryMetrics.dismissDrag.toPx()) onClose() },
                    onVerticalDrag = { change, amount ->
                        change.consume()
                        dragged += amount
                    },
                )
            }
            .pointerInput(visits) { detectSecondaryClicks(::offerToHide) }
            .pointerInput(visits) {
                detectTapGestures(
                    onPress = {
                        onHoldingChange(true)
                        tryAwaitRelease()
                        onHoldingChange(false)
                    },
                    onLongPress = ::offerToHide,
                    onTap = { offset -> currentOnTurn(if (offset.x < size.width / 3f) -1 else 1) },
                )
            },
    )
}

/** Takes right-clicks before the page's own presses, which would turn the page on them. */
private suspend fun PointerInputScope.detectSecondaryClicks(onClick: (Offset) -> Unit) = awaitPointerEventScope {
    while (true) {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        if (event.type != PointerEventType.Press || !event.buttons.isSecondaryPressed) continue
        val change = event.changes.first()
        change.consume()
        onClick(change.position)
    }
}

/** The menu offered where a title was held or right-clicked. */
@Composable
private fun HideTitleMenu(offer: Pair<Long, Offset>?, onHide: (Long) -> Unit, onDismiss: () -> Unit) {
    val position = offer?.second ?: Offset.Zero
    Box(Modifier.offset { IntOffset(position.x.roundToInt(), position.y.roundToInt()) }) {
        DropdownMenu(expanded = offer != null, onDismissRequest = onDismiss) {
            DropdownMenuItem(
                label = stringResource(MR.strings.statistics_recap_hide_title),
                onClick = { offer?.let { onHide(it.first) } },
                icon = MaterialSymbols.Rounded.VisibilityOff,
            )
        }
    }
}

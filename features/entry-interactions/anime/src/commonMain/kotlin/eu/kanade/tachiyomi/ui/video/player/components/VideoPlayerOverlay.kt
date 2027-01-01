package eu.kanade.tachiyomi.ui.video.player.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.zIndex
import app.katari.entry.interactions.player.tools.PlayerTool
import app.katari.entry.viewer.chrome.ui.pointer.LocalMediaControlHover
import app.katari.entry.viewer.chrome.ui.tools.ViewerToolDragPreview
import app.katari.entry.viewer.chrome.ui.tools.ViewerToolItem
import app.katari.entry.viewer.chrome.ui.tools.ViewerToolsArrangingPanel
import app.katari.entry.viewer.chrome.ui.tools.ViewerToolsArrangingScrim
import app.katari.entry.viewer.chrome.ui.tools.ViewerToolsState
import app.katari.entry.viewer.chrome.ui.tools.arrangingNeedsRoom
import app.katari.entry.viewer.chrome.ui.tools.viewerToolPlace
import app.katari.entry.viewer.settings.tools.ViewerToolPlace
import app.katari.presentation.kit.control.MediaDirection
import app.katari.presentation.kit.control.MediaTimelineKeys
import app.katari.presentation.kit.focus.ViewerBarsFocus
import app.katari.presentation.kit.navigation.ViewerPanelArea
import app.katari.presentation.kit.navigation.ViewerPanelEdge
import app.katari.presentation.kit.progress.LoadingIndicator
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import eu.kanade.tachiyomi.source.entry.PlaybackMarker
import eu.kanade.tachiyomi.ui.video.player.VideoPlayerEpisodeListEntry
import eu.kanade.tachiyomi.ui.video.player.gesture.VideoPlayerSeekDirection
import eu.kanade.tachiyomi.ui.video.player.gesture.VideoPlayerSeekFeedbackState
import eu.kanade.tachiyomi.ui.video.player.gesture.VideoPlayerSideGestureFeedbackState
import eu.kanade.tachiyomi.ui.video.player.markers.VideoPlayerChapterName
import eu.kanade.tachiyomi.ui.video.player.markers.VideoPlayerSkipCountdown
import eu.kanade.tachiyomi.ui.video.player.markers.VideoPlayerSkipOffer
import eu.kanade.tachiyomi.ui.video.player.playback.VideoPlayerPlaybackSnapshot
import eu.kanade.tachiyomi.ui.video.player.posture.VideoPlayerPosture
import eu.kanade.tachiyomi.ui.video.player.posture.currentVideoPlayerPosture
import tachiyomi.domain.entry.model.ChapterGroupId
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.EntryProgressState

private const val OVERLAY_BARS_SLIDE_MILLIS = 190
private val overlayBarsSlideAnimationSpec = tween<IntOffset>(OVERLAY_BARS_SLIDE_MILLIS)
private val overlayBarsShiftAnimationSpec = tween<Dp>(OVERLAY_BARS_SLIDE_MILLIS)
private val overlayBarsFadeAnimationSpec = tween<Float>(125)
private val overlayCenterFadeAnimationSpec = tween<Float>(110)

// Where each one's bounds are kept among the controls along the bottom
private const val PANEL = 0
private const val SKIP = 1
private const val SEEK_LINE = 2
private const val SEEK_LINE_PILL = 3
private const val PANEL_PILL = 4
private const val BOTTOM_CONTROLS = 5

// The share of the timeline before the skip button at its end
private const val SEEK_PILL_AT_SKIP_FROM = 0.5f

@Composable
internal fun VideoPlayerOverlay(
    visible: Boolean,
    endScreenVisible: Boolean,
    locked: Boolean,
    videoTitle: String,
    episodeName: String,
    onOpenTitle: () -> Unit,
    playbackSnapshot: VideoPlayerPlaybackSnapshot,
    displayedPositionMs: Long,
    isScrubbing: Boolean,
    episodesDrawerVisible: Boolean,
    currentEpisodeId: Long,
    episodeListItems: List<VideoPlayerEpisodeListEntry>,
    expandedMemberIds: Set<Long>,
    expandedGroupIds: Set<ChapterGroupId>,
    playbackStateByEpisodeId: Map<Long, EntryProgressState>,
    sourceAvailable: Boolean,
    hasPreviousEpisode: Boolean,
    hasNextEpisode: Boolean,
    /** The episode being opened over this one; Previous, Next and the episode list wait until it plays or fails. */
    openingEpisodeId: Long?,
    seekStepSeconds: Int,
    seekFeedbackState: VideoPlayerSeekFeedbackState?,
    seekPreviewState: VideoPlayerSeekPreviewState?,
    seekPreviewPicture: (@Composable (Modifier) -> Unit)?,
    seekPreviewAspectRatio: Float?,
    sideGestureFeedbackState: VideoPlayerSideGestureFeedbackState?,
    hideChromeForSeekFeedback: Boolean,
    onSideGestureFeedbackDismissed: () -> Unit,
    onBack: () -> Unit,
    /** Unlocks the controls; null where they can't be locked. */
    onUnlock: (() -> Unit)?,
    /** The player's tools, which its bars and menu place, and arranging them, which keeps the controls up. */
    tools: ViewerToolsState<PlayerTool>,
    bars: ViewerBarsFocus,
    toolItems: List<ViewerToolItem<PlayerTool>>,
    /** The volume button and slider, where the controls set the volume. */
    volume: (@Composable () -> Unit)?,
    onDismissEpisodes: () -> Unit,
    onEpisodeSelected: (EntryChapter) -> Unit,
    /** Opens the page of an episode locked at its source, where it can be unlocked; null where there's no web view. */
    onOpenLockedEpisode: ((EntryChapter) -> Unit)?,
    onMemberToggled: (Long) -> Unit,
    onGroupToggled: (ChapterGroupId) -> Unit,
    onPreviousEpisode: () -> Unit,
    onSeekBackward: () -> Unit,
    onTogglePlayback: () -> Unit,
    onSeekForward: () -> Unit,
    onNextEpisode: () -> Unit,
    onScrubStarted: () -> Unit,
    onScrubPositionChange: (Long) -> Unit,
    onScrubFinished: () -> Unit,
    onScrubStep: (direction: VideoPlayerSeekDirection, held: Boolean) -> Unit,
    showsRemainingTime: Boolean,
    onToggleRemainingTime: () -> Unit,
    markerBoundariesMs: List<Long>,
    /** The parts that can be skipped, which the timeline tints. */
    markedParts: List<PlaybackMarker>,
    /** The name of the part at a position, such as its chapter or the credits; the playing one follows the time. */
    partAt: (Long) -> VideoPlayerChapterName?,
    /** Lists the chapters; null when there are none. */
    onOpenChapters: (() -> Unit)?,
    skipOffer: VideoPlayerSkipOffer?,
    /** Whether [skipOffer]'s button is up, though it gives way to arranging the tools and to the timeline's preview. */
    skipShown: Boolean,
    skipTakesFocus: Boolean,
    skipCountdown: VideoPlayerSkipCountdown?,
    onSkip: () -> Unit,
    /**
     * Whether a mouse rests on one of the controls, which keeps them shown; the bars around them and the gaps between
     * them don't count. Null where nothing hovers, as on touch screens.
     */
    onPointerOverControlsChange: ((Boolean) -> Unit)?,
    /** How far the bars reach in, each time they are laid out anew. */
    onBarReachChange: (VideoPlayerBarReach) -> Unit,
    /**
     * Where the controls along the bottom are in the window, each time they move, as while they slide in or out: the
     * bottom panel, or the timeline of a seek in its place, and the skip button over its end; empty once none shows.
     */
    onBottomControlsChange: (List<Rect>) -> Unit,
    /** Where a mouse hovers over the timeline, null once it leaves; null where nothing hovers. */
    onTimelineHover: ((Long?) -> Unit)?,
    timelineHoverMs: Long?,
    /** Figures of what plays, at the picture's top start corner, told whether the top bar shows over them. */
    stats: @Composable (controls: Boolean) -> Unit,
    statsShown: Boolean,
    modifier: Modifier = Modifier,
) {
    val controlHover = remember { MutableInteractionSource() }
    val pointerOverControls by controlHover.collectIsHoveredAsState()
    LaunchedEffect(pointerOverControls) { onPointerOverControlsChange?.invoke(pointerOverControls) }
    val hoveredControls = controlHover.takeIf { onPointerOverControlsChange != null }
    var barReach by remember { mutableStateOf(VideoPlayerBarReach(top = 0, bottom = 0)) }
    val arranging = tools.arranging
    val chromeVisible = (arranging || (visible && !hideChromeForSeekFeedback)) && !locked
    // The end screen keeps the top bar for leaving or opening settings; its own Play replaces the transport controls.
    val topBarVisible = chromeVisible || (endScreenVisible && !locked)
    val transportVisible = chromeVisible && (arranging || !endScreenVisible)
    val lockedChromeVisible = visible && !hideChromeForSeekFeedback && locked
    val touch = hoveredControls == null
    // The bar's preview of a frame floats where the button sits, and so does the pill of a seek that landed near the
    // bar's end. Under a mouse a hidden panel leaves the button raised, above the pill.
    val seekPillAtSkip = seekFeedbackState != null &&
        (transportVisible || touch) &&
        seekFeedbackState.positionMs.fractionOf(playbackSnapshot.durationMs) > SEEK_PILL_AT_SKIP_FROM
    val skipVisible = skipShown && !arranging && !isScrubbing && timelineHoverMs == null && !seekPillAtSkip

    val playbackToggleShown = rememberPlaybackToggleShown(
        playWhenReady = playbackSnapshot.playWhenReady,
        enabled = !transportVisible && !endScreenVisible,
    )

    val posture = currentVideoPlayerPosture()
    // Half-open on a table, the picture keeps to the upper half and everything else to the lower one
    val pictureArea = when (posture) {
        is VideoPlayerPosture.Tabletop -> Modifier.fillMaxWidth().height(posture.pictureBottom)
        else -> Modifier.fillMaxSize()
    }
    val controlsArea = when (posture) {
        is VideoPlayerPosture.Tabletop -> Modifier.fillMaxSize().padding(top = posture.controlsTop)
        else -> Modifier.fillMaxSize()
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Under the bars and the arranging panel, over the picture, so arranging leaves the video's gestures alone
        ViewerToolsArrangingScrim(tools, modifier = Modifier.zIndex(1f))
        Box(modifier = controlsArea.zIndex(1f)) {
            VideoPlayerControls(
                posture = posture,
                topBarVisible = topBarVisible,
                transportVisible = transportVisible,
                centreVisible = transportVisible && !arranging,
                playbackToggleVisible = playbackToggleShown,
                lockedChromeVisible = lockedChromeVisible,
                skipVisible = skipVisible,
                skipOffer = skipOffer,
                skipCountdown = skipCountdown,
                skipTakesFocus = skipTakesFocus,
                onSkip = onSkip,
                bars = bars,
                hoveredControls = hoveredControls,
                onBarReachChange = { reach ->
                    barReach = reach
                    onBarReachChange(reach)
                },
                onBottomControlsChange = onBottomControlsChange,
                topBar = {
                    VideoPlayerTopBar(
                        videoTitle = videoTitle,
                        episodeName = episodeName,
                        onOpenTitle = onOpenTitle,
                        onBack = onBack,
                        tools = tools,
                        toolItems = toolItems,
                    )
                },
                bottomPanel = { onPanelPlaced, onSeekPillPlaced ->
                    VideoPlayerBottomPanel(
                        hasPreviousEpisode = hasPreviousEpisode,
                        hasNextEpisode = hasNextEpisode,
                        episodeNavigationEnabled = openingEpisodeId == null,
                        onPreviousEpisode = onPreviousEpisode,
                        onNextEpisode = onNextEpisode,
                        // Where a pointer hovers, the bar is a desktop player's, with Play or Pause in it
                        playback = if (onPointerOverControlsChange != null) {
                            {
                                VideoPlayerBarPlayback(
                                    meansToPlay = playbackSnapshot.meansToPlay,
                                    onTogglePlayback = onTogglePlayback,
                                )
                            }
                        } else {
                            null
                        },
                        position = {
                            VideoPlayerPositionButton(
                                positionMs = displayedPositionMs,
                                durationMs = playbackSnapshot.durationMs,
                                showsRemainingTime = showsRemainingTime,
                                onToggleRemainingTime = onToggleRemainingTime,
                            )
                        },
                        timeline = { slot ->
                            VideoPlayerTimeline(
                                positionMs = displayedPositionMs,
                                durationMs = playbackSnapshot.durationMs,
                                bufferedPositionMs = playbackSnapshot.bufferedPositionMs,
                                isScrubbing = isScrubbing,
                                seekPreviewState = seekPreviewState,
                                seekPreviewPicture = seekPreviewPicture,
                                seekPreviewAspectRatio = seekPreviewAspectRatio,
                                onScrubStarted = onScrubStarted,
                                onScrubPositionChange = onScrubPositionChange,
                                onScrubFinished = onScrubFinished,
                                markerBoundariesMs = markerBoundariesMs,
                                markedParts = markedParts,
                                onHover = onTimelineHover,
                                hoverPositionMs = timelineHoverMs,
                                partAt = partAt,
                                seek = seekFeedbackState,
                                seekShowsTime = !touch,
                                // On a phone the subtitles would rise behind the centre buttons, so they stay
                                onSeekPillPlaced = if (touch) null else onSeekPillPlaced,
                                keys = MediaTimelineKeys(
                                    onStep = { forward, held ->
                                        onScrubStep(
                                            if (forward) {
                                                VideoPlayerSeekDirection.Forward
                                            } else {
                                                VideoPlayerSeekDirection.Backward
                                            },
                                            held,
                                        )
                                    },
                                    onPress = onTogglePlayback,
                                ),
                                modifier = slot,
                            )
                        },
                        duration = videoPlayerDurationLabel(playbackSnapshot.durationMs.coerceAtLeast(0L)),
                        tools = { transport ->
                            VideoPlayerTimelineToolbar(
                                transport = transport,
                                volume = volume,
                                chapter = partAt(displayedPositionMs)?.let { playing ->
                                    { slot ->
                                        VideoPlayerChapterLabel(
                                            name = playing,
                                            onClick = onOpenChapters,
                                            modifier = slot,
                                        )
                                    }
                                },
                                tools = tools,
                                toolItems = toolItems,
                            )
                        },
                        showsTimeline = !tools.arrangingNeedsRoom(),
                        onPanelPlaced = onPanelPlaced,
                        // As on the top panel, an arranging drop anywhere on the panel joins its tools
                        modifier = Modifier.viewerToolPlace(tools, ViewerToolPlace.BottomRow),
                    )
                },
                seek = seekFeedbackState?.takeUnless { transportVisible },
                seekTimeline = { seek, onPlaced ->
                    VideoPlayerSeekTimeline(
                        seek = seek,
                        durationMs = playbackSnapshot.durationMs,
                        bufferedPositionMs = playbackSnapshot.bufferedPositionMs,
                        markerBoundariesMs = markerBoundariesMs,
                        markedParts = markedParts,
                        onPlaced = onPlaced,
                    )
                },
                centre = {
                    VideoPlayerCenterControls(
                        meansToPlay = playbackSnapshot.meansToPlay,
                        isLoading = playbackSnapshot.isLoading,
                        seekStepSeconds = seekStepSeconds,
                        onSeekBackward = onSeekBackward,
                        onTogglePlayback = onTogglePlayback,
                        onSeekForward = onSeekForward,
                    )
                },
                playbackToggle = {
                    VideoPlayerPlaybackToggleIndicator(
                        meansToPlay = playbackSnapshot.meansToPlay,
                        isLoading = playbackSnapshot.isLoading,
                    )
                },
                arrangingPanel = {
                    ViewerToolsArrangingPanel(
                        tools,
                        toolItems,
                        Modifier.align(Alignment.Center),
                    )
                },
                locked = {
                    // Only controls that can be locked are ever locked.
                    onUnlock?.let { unlock ->
                        VideoPlayerLockedOverlay(
                            onUnlock = unlock,
                            tools = tools,
                            toolItems = toolItems,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                },
            )
        }

        Box(modifier = pictureArea) {
            CompositionLocalProvider(LocalMediaControlHover provides hoveredControls) {
                VideoPlayerStatsPlace(
                    visible = statsShown,
                    // Half-open on a table the bars are on the other half
                    barReach = barReach.takeIf { topBarVisible && posture !is VideoPlayerPosture.Tabletop },
                ) {
                    stats(topBarVisible)
                }
            }

            AnimatedVisibility(
                visible = playbackSnapshot.isLoading && !chromeVisible && !playbackToggleShown,
                modifier = Modifier.align(Alignment.Center),
                enter = fadeIn(animationSpec = overlayCenterFadeAnimationSpec),
                exit = fadeOut(animationSpec = overlayCenterFadeAnimationSpec),
            ) {
                LoadingIndicator(
                    modifier = Modifier.size(KatariTheme.sizes.iconLarge),
                    tone = ContentTone.OnMedia,
                )
            }

            VideoPlayerSideGestureFeedback(
                feedbackState = sideGestureFeedbackState,
                onDismissed = onSideGestureFeedbackDismissed,
                modifier = Modifier.fillMaxSize(),
            )
        }

        if (!locked) {
            VideoPlayerEpisodesDrawer(
                visible = episodesDrawerVisible,
                episodeListItems = episodeListItems,
                expandedMemberIds = expandedMemberIds,
                expandedGroupIds = expandedGroupIds,
                currentEpisodeId = currentEpisodeId,
                openingEpisodeId = openingEpisodeId,
                playbackStateByEpisodeId = playbackStateByEpisodeId,
                sourceAvailable = sourceAvailable,
                onEpisodeClick = onEpisodeSelected,
                onLockedEpisodeClick = onOpenLockedEpisode,
                onMemberClick = onMemberToggled,
                onGroupClick = onGroupToggled,
                onDismissRequest = onDismissEpisodes,
                modifier = controlsArea.zIndex(3f),
            )
        }

        ViewerToolDragPreview(tools, modifier = Modifier.zIndex(4f))
    }
}

/** [content] at the picture's top start corner, in the room between the bars while they show and reach in by [barReach]. */
@Composable
private fun VideoPlayerStatsPlace(visible: Boolean, barReach: VideoPlayerBarReach?, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val top by animateDpAsState(
        targetValue = with(density) {
            barReach?.top?.toDp() ?: (WindowInsets.safeDrawing.getTop(density).toDp() + KatariTheme.spacing.m)
        },
        animationSpec = overlayBarsShiftAnimationSpec,
    )
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = overlayBarsFadeAnimationSpec),
        exit = fadeOut(animationSpec = overlayBarsFadeAnimationSpec),
        modifier = Modifier
            .videoPlayerSafeContentPadding()
            .padding(
                start = KatariTheme.spacing.m,
                top = top,
                end = KatariTheme.spacing.m,
                bottom = with(density) { (barReach?.bottom ?: 0).toDp() },
            ),
    ) {
        content()
    }
}

/**
 * The bars, the centre buttons and the locked controls, laid out in the area the [posture] leaves them. Book posture
 * keeps the centre buttons in the start half, off the crease, and tabletop stacks them between the bars.
 */
@Composable
private fun BoxScope.VideoPlayerControls(
    posture: VideoPlayerPosture,
    topBarVisible: Boolean,
    transportVisible: Boolean,
    centreVisible: Boolean,
    playbackToggleVisible: Boolean,
    lockedChromeVisible: Boolean,
    skipVisible: Boolean,
    skipOffer: VideoPlayerSkipOffer?,
    skipCountdown: VideoPlayerSkipCountdown?,
    skipTakesFocus: Boolean,
    onSkip: () -> Unit,
    bars: ViewerBarsFocus,
    /** Where the controls report a mouse on them; null where nothing hovers, as on touch screens. */
    hoveredControls: MutableInteractionSource?,
    onBarReachChange: (VideoPlayerBarReach) -> Unit,
    onBottomControlsChange: (List<Rect>) -> Unit,
    topBar: @Composable () -> Unit,
    /** The bottom panel, given where to report where it is, and the pill of a seek over its timeline. */
    bottomPanel: @Composable (
        onPanelPlaced: (LayoutCoordinates) -> Unit,
        onSeekPillPlaced: (Rect?) -> Unit,
    ) -> Unit,
    /** A seek to show while the bottom panel is hidden, on a [seekTimeline] given where to report where it is. */
    seek: VideoPlayerSeekFeedbackState?,
    seekTimeline: @Composable (VideoPlayerSeekFeedbackState, onPlaced: (line: Rect?, pill: Rect?) -> Unit) -> Unit,
    centre: @Composable () -> Unit,
    /** Play or Pause where [centre] has it, for the moment it shows without the other controls. */
    playbackToggle: @Composable () -> Unit,
    /** The arranging panel, between the bars while the tools are arranged. */
    arrangingPanel: @Composable BoxScope.() -> Unit,
    locked: @Composable () -> Unit,
) {
    var topBarHeight by remember { mutableIntStateOf(0) }
    var bottomBarHeight by remember { mutableIntStateOf(0) }

    // The bottom panel's height: the skip button sits on the panel while it shows
    var bottomPanelHeight by remember { mutableIntStateOf(0) }
    // A pointer keeps the button there while the panel hides, so it never moves under the pointer. By touch it
    // follows the panel down to the edge rather than hold a raised spot over the picture.
    val holdsSkipLift = hoveredControls != null || transportVisible
    // Where each of them is, reported with the others as they move
    val bottomControls = remember { arrayOfNulls<Rect>(BOTTOM_CONTROLS) }
    val placeBottomControl = { index: Int, bounds: Rect? ->
        bottomControls[index] = bounds
        onBottomControlsChange(bottomControls.filterNotNull())
    }
    val skipLift by animateDpAsState(
        targetValue = if (holdsSkipLift && bottomPanelHeight > 0) {
            with(LocalDensity.current) { bottomPanelHeight.toDp() } + KatariTheme.spacing.s
        } else {
            // On the panel's margin, and there until the panel has shown once
            KatariTheme.sizes.none
        },
        animationSpec = overlayBarsShiftAnimationSpec,
    )
    LaunchedEffect(topBarHeight, bottomBarHeight) {
        if (topBarHeight > 0 && bottomBarHeight > 0) {
            onBarReachChange(VideoPlayerBarReach(top = topBarHeight, bottom = bottomBarHeight))
        }
    }
    CompositionLocalProvider(
        LocalMediaControlHover provides hoveredControls,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(2f),
        ) {
            AnimatedVisibility(
                visible = topBarVisible,
                enter = slideInVertically(
                    initialOffsetY = { -it },
                    animationSpec = overlayBarsSlideAnimationSpec,
                ) + fadeIn(animationSpec = overlayBarsFadeAnimationSpec),
                exit = slideOutVertically(
                    targetOffsetY = { -it },
                    animationSpec = overlayBarsSlideAnimationSpec,
                ) + fadeOut(animationSpec = overlayBarsFadeAnimationSpec),
            ) {
                VideoPlayerChromeContainer(
                    modifier = Modifier.onSizeChanged { topBarHeight = it.height },
                    contentAlignment = Alignment.TopCenter,
                ) {
                    topBar()
                }
            }

            // Half-open on a table the centre buttons sit between the bars rather than over the picture
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (posture is VideoPlayerPosture.Tabletop) {
                    VideoPlayerCentreButtons(
                        visible = centreVisible,
                        modifier = Modifier.fillMaxSize(),
                        centre = centre,
                    )
                }
                arrangingPanel()
            }

            AnimatedVisibility(
                visible = transportVisible,
                enter = slideInVertically(
                    initialOffsetY = { it },
                    animationSpec = overlayBarsSlideAnimationSpec,
                ) + fadeIn(animationSpec = overlayBarsFadeAnimationSpec),
                exit = slideOutVertically(
                    targetOffsetY = { it },
                    animationSpec = overlayBarsSlideAnimationSpec,
                ) + fadeOut(animationSpec = overlayBarsFadeAnimationSpec),
            ) {
                DisposableEffect(Unit) {
                    onDispose { placeBottomControl(PANEL, null) }
                }
                VideoPlayerChromeContainer(
                    modifier = Modifier.onSizeChanged { bottomBarHeight = it.height },
                    contentAlignment = Alignment.Center,
                ) {
                    bottomPanel(
                        { panel ->
                            bottomPanelHeight = panel.size.height
                            placeBottomControl(PANEL, panel.boundsInWindow())
                        },
                        { pill -> placeBottomControl(PANEL_PILL, pill) },
                    )
                }
            }
        }

        VideoPlayerSeekTimelinePlace(
            seek = seek,
            onPlaced = { line, pill ->
                placeBottomControl(SEEK_LINE, line)
                placeBottomControl(SEEK_LINE_PILL, pill)
            },
            modifier = Modifier.align(Alignment.BottomCenter).zIndex(1f),
            content = seekTimeline,
        )

        // Over the bottom panel's end
        MediaDirection {
            ViewerPanelArea(
                edge = ViewerPanelEdge.Bottom,
                modifier = Modifier.align(Alignment.BottomCenter).zIndex(2f),
            ) {
                AnimatedVisibility(
                    visible = skipVisible,
                    modifier = Modifier.align(Alignment.End),
                    enter = fadeIn(animationSpec = overlayBarsFadeAnimationSpec),
                    exit = fadeOut(animationSpec = overlayBarsFadeAnimationSpec),
                ) {
                    DisposableEffect(Unit) {
                        onDispose { placeBottomControl(SKIP, null) }
                    }
                    skipOffer?.let { offer ->
                        VideoPlayerSkipButton(
                            offer = offer,
                            countdown = skipCountdown,
                            onClick = onSkip,
                            takesFocus = skipTakesFocus,
                            bars = bars,
                            modifier = Modifier
                                .padding(bottom = skipLift)
                                .onGloballyPositioned { placeBottomControl(SKIP, it.boundsInWindow()) },
                        )
                    }
                }
            }
        }

        if (posture !is VideoPlayerPosture.Tabletop) {
            val place = when (posture) {
                is VideoPlayerPosture.Book -> Modifier.align(Alignment.CenterStart).width(posture.startHalfWidth)
                else -> Modifier.align(Alignment.Center)
            }.zIndex(1f)
            VideoPlayerCentreButtons(visible = centreVisible, modifier = place, centre = centre)
            // Not half-open on a table, where the controls never hide
            VideoPlayerCentreButtons(visible = playbackToggleVisible, modifier = place, centre = playbackToggle)
        }

        AnimatedVisibility(
            visible = lockedChromeVisible,
            modifier = Modifier.align(Alignment.TopCenter),
            enter = fadeIn(animationSpec = overlayCenterFadeAnimationSpec) +
                scaleIn(
                    animationSpec = tween(120),
                    initialScale = 0.94f,
                ),
            exit = fadeOut(animationSpec = overlayCenterFadeAnimationSpec) +
                scaleOut(
                    animationSpec = tween(100),
                    targetScale = 0.97f,
                ),
        ) {
            VideoPlayerChromeContainer(
                contentAlignment = Alignment.TopCenter,
            ) {
                locked()
            }
        }
    }
}

/** Slides [content] in for [seek] as the bottom panel does, and out with the last one once it is null. */
@Composable
private fun VideoPlayerSeekTimelinePlace(
    seek: VideoPlayerSeekFeedbackState?,
    onPlaced: (line: Rect?, pill: Rect?) -> Unit,
    modifier: Modifier,
    content: @Composable (VideoPlayerSeekFeedbackState, onPlaced: (line: Rect?, pill: Rect?) -> Unit) -> Unit,
) {
    var shown by remember { mutableStateOf(seek) }
    LaunchedEffect(seek) { if (seek != null) shown = seek }
    AnimatedVisibility(
        visible = seek != null,
        modifier = modifier,
        enter = slideInVertically(
            initialOffsetY = { it },
            animationSpec = overlayBarsSlideAnimationSpec,
        ) + fadeIn(animationSpec = overlayBarsFadeAnimationSpec),
        exit = slideOutVertically(
            targetOffsetY = { it },
            animationSpec = overlayBarsSlideAnimationSpec,
        ) + fadeOut(animationSpec = overlayBarsFadeAnimationSpec),
    ) {
        DisposableEffect(Unit) {
            onDispose { onPlaced(null, null) }
        }
        (seek ?: shown)?.let { content(it, onPlaced) }
    }
}

@Composable
private fun VideoPlayerCentreButtons(
    visible: Boolean,
    modifier: Modifier,
    centre: @Composable () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(animationSpec = overlayCenterFadeAnimationSpec) +
            scaleIn(
                animationSpec = tween(120),
                initialScale = 0.94f,
            ),
        exit = fadeOut(animationSpec = overlayCenterFadeAnimationSpec) +
            scaleOut(
                animationSpec = tween(100),
                targetScale = 0.97f,
            ),
    ) {
        VideoPlayerChromeContainer(modifier = Modifier.fillMaxSize(), matchParentHeight = true) {
            centre()
        }
    }
}

@Composable
internal fun VideoPlayerChromeContainer(
    modifier: Modifier = Modifier,
    matchParentHeight: Boolean = false,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (matchParentHeight) {
                    Modifier.fillMaxHeight()
                } else {
                    Modifier
                },
            ),
        contentAlignment = contentAlignment,
        content = content,
    )
}

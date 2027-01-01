package eu.kanade.tachiyomi.ui.video.player.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.katari.entry.interactions.anime.introtimes.IntroTimesService
import app.katari.entry.interactions.player.PlaybackSpeed
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.RestartAlt
import app.katari.icons.materialsymbols.rounded.Settings
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.chip.FilterChip
import app.katari.presentation.kit.list.ChipsRow
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.RowGroupGap
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.list.TitleChoiceMark
import app.katari.presentation.kit.menu.DropdownMenuItem
import app.katari.presentation.kit.sheet.ViewerSettingsPages
import app.katari.presentation.kit.sheet.ViewerSettingsSubpage
import app.katari.presentation.kit.theme.TextRole
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.source.entry.PlaybackSelection
import eu.kanade.tachiyomi.ui.video.player.VideoAdaptiveQualityPreference
import eu.kanade.tachiyomi.ui.video.player.VideoPlaybackUiState
import eu.kanade.tachiyomi.ui.video.player.VideoPlayerSubtitleSelection
import eu.kanade.tachiyomi.ui.video.player.audio.AudioTimingState
import eu.kanade.tachiyomi.ui.video.player.brightness.VideoPlayerBrightness
import eu.kanade.tachiyomi.ui.video.player.defaultSubtitleSelection
import eu.kanade.tachiyomi.ui.video.player.engine.MpvTrackPick
import eu.kanade.tachiyomi.ui.video.player.externalSubtitleOptions
import eu.kanade.tachiyomi.ui.video.player.introtimes.VideoPlayerIntroTimesState
import eu.kanade.tachiyomi.ui.video.player.markers.VideoPlayerChapter
import eu.kanade.tachiyomi.ui.video.player.quality.qualityHeights
import eu.kanade.tachiyomi.ui.video.player.quality.selectionFor
import eu.kanade.tachiyomi.ui.video.player.quality.shownQuality
import eu.kanade.tachiyomi.ui.video.player.recovery.VideoSourceChoice
import eu.kanade.tachiyomi.ui.video.player.resolvePreviewSubtitleSelection
import eu.kanade.tachiyomi.ui.video.player.subtitleSelectionKey
import tachiyomi.core.common.preference.Preference
import tachiyomi.domain.entry.model.PictureFraming
import tachiyomi.domain.entry.model.PlayerEngineOverride
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.stringResource

/** A section the settings can open at: from the row under the timeline, a notice or a problem screen. */
internal enum class VideoPlayerSettingsSection { Dub, Server, Stream, SourceQuality, Speed, Subtitles, Chapters }

internal val VideoSourceChoice.settingsSection: VideoPlayerSettingsSection
    get() = when (this) {
        VideoSourceChoice.Server -> VideoPlayerSettingsSection.Server
        VideoSourceChoice.Dub -> VideoPlayerSettingsSection.Dub
        VideoSourceChoice.Quality -> VideoPlayerSettingsSection.SourceQuality
        VideoSourceChoice.Stream -> VideoPlayerSettingsSection.Stream
    }

/** The player's tabs, in the order of the slots every viewer's settings share. */
internal enum class VideoPlayerSettingsTab(val title: StringResource) {
    Playback(MR.strings.pref_anime_playback),
    Picture(MR.strings.anime_playback_picture),
    SubtitlesAudio(MR.strings.viewer_settings_subtitles_audio),
    Source(MR.strings.viewer_settings_source),
}

/** What a row of the tabs opens in their place, for settings that are long and rarely changed. */
private enum class VideoPlayerSettingsPage { Source, IntroTimes, Chapters }

private val VideoPlayerSettingsSection.tab: VideoPlayerSettingsTab
    get() = when (this) {
        VideoPlayerSettingsSection.Dub, VideoPlayerSettingsSection.Server, VideoPlayerSettingsSection.Stream,
        VideoPlayerSettingsSection.SourceQuality,
        -> VideoPlayerSettingsTab.Source
        VideoPlayerSettingsSection.Speed, VideoPlayerSettingsSection.Chapters -> VideoPlayerSettingsTab.Playback
        VideoPlayerSettingsSection.Subtitles -> VideoPlayerSettingsTab.SubtitlesAudio
    }

private val VideoPlayerSettingsSection.page: VideoPlayerSettingsPage?
    get() = when (this) {
        VideoPlayerSettingsSection.Dub, VideoPlayerSettingsSection.Server, VideoPlayerSettingsSection.Stream,
        VideoPlayerSettingsSection.SourceQuality,
        -> VideoPlayerSettingsPage.Source
        VideoPlayerSettingsSection.Chapters -> VideoPlayerSettingsPage.Chapters
        VideoPlayerSettingsSection.Speed, VideoPlayerSettingsSection.Subtitles -> null
    }

/**
 * The player's settings for [title], in tabs. Speed, picture, playback quality, subtitles and audio change as soon as
 * they're tapped, a quality the playing stream lacks by loading another one at the same place. Dub, server, stream and
 * source quality each reload the stream, so on the Source page they collect into a draft that Apply commits in one
 * reload and Back drops, and the page's reset button leaves them all to Katari; while a different dub or server is
 * drafted, the options offered are its own and a subtitle pick there joins the draft.
 */
@Composable
internal fun ColumnScope.VideoPlayerSettingsContent(
    title: String,
    playback: VideoPlaybackUiState,
    initialSection: VideoPlayerSettingsSection?,
    onDismissRequest: () -> Unit,
    onSelectSpeed: (PlaybackSpeed) -> Unit,
    onSelectPicture: (PictureFraming) -> Unit,
    /** The brightness whose extra dim a slider sets; null where the panel leaves it to a swipe, as on Android. */
    extraDim: VideoPlayerBrightness?,
    /** The setting a quality picked for the series stands in for. */
    qualitySetting: Preference<*>,
    /** One of the settings of the default subtitle look, which the series' own look stands in for. */
    subtitleLookSetting: Preference<*>,
    /** The series' upscaling, scaling filter and sharpening, under the picture's own settings. */
    pictureEnhancement: @Composable () -> Unit,
    onSelectQuality: (VideoAdaptiveQualityPreference) -> Unit,
    onSelectSubtitle: (VideoPlayerSubtitleSelection) -> Unit,
    onSelectAudioTrack: (String) -> Unit,
    onApplySource: (PlaybackSelection, VideoPlayerSubtitleSelection?) -> Unit,
    /** Leaves the dub, server, stream and quality to Katari again, dropping the ones picked for the title. */
    onUseAutomaticSource: () -> Unit,
    onOpenDefaultSettings: () -> Unit,
    /** Starts arranging the player's tools on its bars, from a row ending the Playback tab. */
    onArrangeTools: () -> Unit,
    onReset: () -> Unit,
    onPreviewSourceSelection: (PlaybackSelection) -> Unit,
    onOpenSubtitleSettings: () -> Unit,
    /** The playing subtitle's timing, null while no subtitle whose timing can be set plays. */
    subtitleTimingDelayMs: Long?,
    onAdjustSubtitleTiming: () -> Unit,
    /** The audio timing, null while the sound output it would be kept for isn't known yet. */
    audioTiming: AudioTimingState?,
    onAdjustAudioTiming: () -> Unit,
    /** The title's engine choice; null where the platform has one engine, which hides the Player row. */
    engine: VideoPlayerEngineChoice?,
    onSelectEngine: (PlayerEngineOverride?) -> Unit,
    chapters: List<VideoPlayerChapter>,
    currentChapter: VideoPlayerChapter?,
    onSelectChapter: (VideoPlayerChapter) -> Unit,
    /** The title's skip choice; null when nothing in the episode is marked to skip. */
    markerSkip: (@Composable () -> Unit)?,
    /** Where the episode's times looked up online stand, shown under [markerSkip]; null when none are looked up. */
    introTimes: VideoPlayerIntroTimesState?,
    onChangeIntroTimes: (IntroTimesService) -> Unit,
    onRetryIntroTimes: (IntroTimesService) -> Unit,
    /** Opens the online subtitle search; null while finding subtitles online is off. */
    onFindOnline: (() -> Unit)?,
    /** A page opened from one of these pages that the caller draws, such as a service's match page. */
    openedPage: ViewerSettingsSubpage?,
    /**
     * The episode opening over this one, if any. Its source is being asked meanwhile, so the dub, server, stream and
     * quality, which ask it again, wait until that episode plays or fails, and Reset with them.
     */
    openingEpisodeName: String?,
) {
    val activeSource = playback.persistedSourceSelection
    val sourceOptions = VideoSourceOptions(
        listed = playback.playbackData,
        current = playback.sourceSelection,
        active = activeSource,
        preview = playback.preview,
    )
    var sourceDraft by remember(activeSource) { mutableStateOf(activeSource) }
    // Null until a subtitle is picked for a drafted dub; until then the current choice carries over where it can.
    var draftedSubtitle by remember(activeSource) { mutableStateOf<VideoPlayerSubtitleSelection?>(null) }
    val sourceRows = videoSourceRows(sourceOptions, sourceDraft)
    val playingSubtitleOptions = run {
        val mpvOnlyKeys = playback.subtitleOptions.filter { it.needsMpv }.mapTo(HashSet()) { it.key }
        (
            externalSubtitleOptions(playback.subtitles) + playback.subtitleOptions.filter {
                it.selection is VideoPlayerSubtitleSelection.Embedded
            }
            ).distinctBy { it.key }
            .map { it.copy(needsMpv = it.key in mpvOnlyKeys) }
    }
    val showSubtitles = playingSubtitleOptions.any { it.selection != VideoPlayerSubtitleSelection.None }
    val showAudioTracks = playback.audioTracks.size > 1
    val shownAudioTiming = audioTiming?.takeIf { playback.audioTracks.isNotEmpty() }
    // With no engine to switch to, a track the engine marks undecodable has no player that would play it.
    val trackPick = engine?.trackPick ?: MpvTrackPick.Unavailable
    val tabs = buildList {
        add(VideoPlayerSettingsTab.Playback)
        add(VideoPlayerSettingsTab.Picture)
        val subtitlesAudio = showSubtitles || showAudioTracks || onFindOnline != null || shownAudioTiming != null
        if (subtitlesAudio) add(VideoPlayerSettingsTab.SubtitlesAudio)
        if (sourceRows.showsAny || engine != null) add(VideoPlayerSettingsTab.Source)
    }
    var page by remember { mutableStateOf(initialSection?.page) }

    VideoSourcePreviewEffect(sourceOptions, sourceDraft, onPreviewSourceSelection)

    val cancelSource = {
        sourceDraft = activeSource
        draftedSubtitle = null
    }
    val subpage = openedPage ?: when (page) {
        VideoPlayerSettingsPage.Source -> ViewerSettingsSubpage(
            title = stringResource(MR.strings.anime_playback_change_source),
            onBack = {
                cancelSource()
                page = null
            },
            actions = {
                IconButton(
                    icon = MaterialSymbols.Rounded.RestartAlt,
                    contentDescription = stringResource(MR.strings.anime_playback_source_automatic),
                    onClick = {
                        onUseAutomaticSource()
                        onDismissRequest()
                    },
                    enabled = openingEpisodeName == null,
                )
            },
        ) {
            Column(modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                VideoSourceRowsColumn(
                    rows = sourceRows,
                    draft = sourceDraft,
                    options = sourceOptions,
                    onDraft = { draft ->
                        if (draft.dubKey != sourceDraft.dubKey || draft.serverKey != sourceDraft.serverKey) {
                            draftedSubtitle = null
                        }
                        sourceDraft = draft
                    },
                    onRetryPreview = { onPreviewSourceSelection(sourceDraft) },
                    onCancel = cancelSource,
                    onApply = {
                        val previewSubtitles = playback.preview.subtitles.orEmpty()
                        val selected = draftedSubtitle
                            ?: resolvePreviewSubtitleSelection(playback.currentSubtitle, previewSubtitles)
                        // An embedded track belongs to the stream being replaced.
                        val subtitle = when {
                            sourceRows.matchesCurrent -> null
                            selected is VideoPlayerSubtitleSelection.Embedded ->
                                defaultSubtitleSelection(previewSubtitles)
                            else -> selected
                        }
                        onApplySource(sourceDraft, subtitle)
                        onDismissRequest()
                    },
                    openingEpisodeName = openingEpisodeName,
                )
                if (!sourceRows.matchesCurrent) {
                    DraftedSubtitleRow(
                        playback = playback,
                        loading = sourceRows.previewLoading && playback.preview.subtitles == null,
                        selected = draftedSubtitle,
                        trackPick = trackPick,
                        onSelect = { draftedSubtitle = it },
                    )
                }
            }
        }
        VideoPlayerSettingsPage.IntroTimes -> introTimes?.let { state ->
            ViewerSettingsSubpage(title = stringResource(MR.strings.anime_intro_times), onBack = { page = null }) {
                Column(modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    VideoPlayerIntroTimesRows(state = state, onChange = onChangeIntroTimes, onRetry = onRetryIntroTimes)
                }
            }
        }
        VideoPlayerSettingsPage.Chapters -> ViewerSettingsSubpage(
            title = stringResource(MR.strings.anime_chapters),
            onBack = { page = null },
        ) {
            VideoPlayerChapterList(chapters = chapters, current = currentChapter, onSelect = onSelectChapter)
        }
        null -> null
    }

    val settingsMenu: @Composable ColumnScope.(close: () -> Unit) -> Unit = { close ->
        DropdownMenuItem(
            label = stringResource(MR.strings.action_open_default_player_settings),
            onClick = {
                close()
                onOpenDefaultSettings()
            },
            icon = MaterialSymbols.Rounded.Settings,
        )
        DropdownMenuItem(
            label = stringResource(MR.strings.viewer_settings_reset),
            onClick = {
                close()
                onReset()
                onDismissRequest()
            },
            icon = MaterialSymbols.Rounded.RestartAlt,
            enabled = openingEpisodeName == null,
        )
    }

    ViewerSettingsPages(
        scope = title,
        tabs = tabs,
        tabTitle = { stringResource(it.title) },
        menu = settingsMenu,
        subpage = subpage,
        initialTab = initialSection?.tab,
    ) { tab ->
        when (tab) {
            VideoPlayerSettingsTab.Playback -> {
                VideoPlayerSpeedRow(speed = playback.sessionPlaybackSpeed, onSelect = onSelectSpeed)
                VideoPlaybackQualityRow(
                    playback = playback,
                    setting = qualitySetting,
                    canAskSource = openingEpisodeName == null,
                    onSelect = onSelectQuality,
                )
                markerSkip?.invoke()
                // The rows in between have no card and bring their own space
                if (playback.qualityHeights.isEmpty() && markerSkip == null) RowGroupGap()
                RowGroup {
                    if (markerSkip != null && introTimes != null) {
                        row {
                            val title = stringResource(MR.strings.anime_intro_times)
                            SettingsRow(
                                title = title,
                                titleSuffix = { TitleChoiceMark(title) },
                                subtitle = introTimesSummary(introTimes),
                                opensPage = true,
                                onClick = { page = VideoPlayerSettingsPage.IntroTimes },
                            )
                        }
                    }
                    if (chapters.isNotEmpty()) {
                        row {
                            SettingsRow(
                                title = stringResource(MR.strings.anime_chapters),
                                subtitle = chapters.map { it.name.text() }.joinToLine(),
                                subtitleMaxLines = 2,
                                opensPage = true,
                                onClick = { page = VideoPlayerSettingsPage.Chapters },
                            )
                        }
                    }
                    row {
                        SettingsRow(
                            title = stringResource(MR.strings.viewer_tools_arrange),
                            subtitle = stringResource(MR.strings.viewer_setting_for_every_video),
                            onClick = onArrangeTools,
                        )
                    }
                }
            }
            VideoPlayerSettingsTab.Picture -> {
                VideoPlayerPictureRow(framing = playback.pictureFraming, onSelect = onSelectPicture)
                if (extraDim != null) VideoPlayerExtraDimRow(brightness = extraDim)
                pictureEnhancement()
            }
            VideoPlayerSettingsTab.SubtitlesAudio -> {
                // An episode without subtitles of its own still offers the search, beside Off.
                if (showSubtitles || onFindOnline != null) {
                    SubtitlePlaybackOptionRow(
                        options = playingSubtitleOptions,
                        selectedKey = subtitleSelectionKey(playback.currentSubtitle),
                        trackPick = trackPick,
                        onSelect = { key ->
                            playingSubtitleOptions.firstOrNull { it.key == key }?.selection?.let(onSelectSubtitle)
                        },
                        onOpenSubtitleSettings = onOpenSubtitleSettings,
                        lookSetting = subtitleLookSetting,
                        timingDelayMs = subtitleTimingDelayMs,
                        onAdjustTiming = onAdjustSubtitleTiming,
                        onFindOnline = onFindOnline,
                    )
                }
                if (showAudioTracks) {
                    AudioTrackRow(
                        tracks = playback.audioTracks,
                        currentKey = playback.currentAudioTrackKey,
                        trackPick = trackPick,
                        onSelect = onSelectAudioTrack,
                    )
                }
                shownAudioTiming?.let { AudioTimingRow(state = it, onAdjust = onAdjustAudioTiming) }
            }
            VideoPlayerSettingsTab.Source -> {
                if (sourceRows.showsAny) {
                    RowGroup {
                        row {
                            val title = stringResource(MR.strings.anime_playback_change_source)
                            SettingsRow(
                                title = title,
                                titleSuffix = { TitleChoiceMark(title) },
                                subtitle = videoSourceRows(sourceOptions, sourceOptions.current)
                                    .playingSummary(sourceOptions.current)
                                    .ifEmpty { null },
                                opensPage = true,
                                onClick = { page = VideoPlayerSettingsPage.Source },
                            )
                        }
                    }
                }
                if (engine != null) VideoPlayerEngineRow(choice = engine, onSelect = onSelectEngine)
            }
        }
    }
}

/**
 * Auto and every height the site has for what plays. A height the playing stream lacks loads another one, which waits
 * while the source can't be asked ([canAskSource]).
 */
@Composable
private fun VideoPlaybackQualityRow(
    playback: VideoPlaybackUiState,
    setting: Preference<*>,
    canAskSource: Boolean,
    onSelect: (VideoAdaptiveQualityPreference) -> Unit,
) {
    val heights = playback.qualityHeights
    if (heights.isEmpty()) return
    val selected = playback.shownQuality
    val qualities = listOf(VideoAdaptiveQualityPreference.Auto) +
        heights.map(VideoAdaptiveQualityPreference::SpecificHeight)
    val title = stringResource(MR.strings.anime_playback_quality)
    ChipsRow(title = title, titleSuffix = { TitleChoiceMark(title, TextRole.GroupLabel, setting) }) {
        qualities.forEach { quality ->
            FilterChip(
                label = quality.heightOrNull()?.let { "${it}p" }
                    ?: stringResource(MR.strings.anime_playback_quality_auto),
                selected = quality == selected,
                onClick = { if (quality != selected) onSelect(quality) },
                enabled = canAskSource || quality == selected || playback.selectionFor(quality) == null,
            )
        }
    }
}

/** The subtitles of a drafted dub or server, picked to play once the draft is applied. */
@Composable
private fun DraftedSubtitleRow(
    playback: VideoPlaybackUiState,
    loading: Boolean,
    selected: VideoPlayerSubtitleSelection?,
    trackPick: MpvTrackPick,
    onSelect: (VideoPlayerSubtitleSelection) -> Unit,
) {
    val previewSubtitles = playback.preview.subtitles.orEmpty()
    val options = externalSubtitleOptions(previewSubtitles)
    when {
        loading -> LoadingPlaybackOptionRow(titleRes = MR.strings.pref_anime_subtitles)
        options.any { it.selection != VideoPlayerSubtitleSelection.None } -> SubtitlePlaybackOptionRow(
            options = options,
            selectedKey = subtitleSelectionKey(
                selected ?: resolvePreviewSubtitleSelection(playback.currentSubtitle, previewSubtitles),
            ),
            trackPick = trackPick,
            onSelect = { key -> options.firstOrNull { it.key == key }?.selection?.let(onSelect) },
            onOpenSubtitleSettings = null,
            lookSetting = null,
            // The timing is the playing subtitle's
            timingDelayMs = null,
            onAdjustTiming = {},
        )
    }
}

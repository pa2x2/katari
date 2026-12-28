package eu.kanade.tachiyomi.ui.video.player.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import app.katari.entry.interactions.anime.state.durationMs
import app.katari.entry.interactions.anime.state.placeIn
import app.katari.entry.viewer.chrome.ui.group.chapterGroupTitle
import app.katari.entry.viewer.chrome.ui.lock.chapterLock
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredroundedfilled.ViewList
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.layout.scrollToItemInMiddle
import app.katari.presentation.kit.list.ChapterLock
import app.katari.presentation.kit.list.ChapterRow
import app.katari.presentation.kit.list.ChapterStateLabels
import app.katari.presentation.kit.list.CollapsibleRowGroupHeader
import app.katari.presentation.kit.list.CollapsibleRowGroupSubheader
import app.katari.presentation.kit.list.RowGroupItem
import app.katari.presentation.kit.list.RowGroupNote
import app.katari.presentation.kit.list.RowGroupPosition
import app.katari.presentation.kit.progress.LoadingIndicator
import app.katari.presentation.kit.sheet.OverlayListDrawer
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.tachiyomi.ui.video.player.VideoPlayerEpisodeListEntry
import tachiyomi.domain.entry.model.ChapterGroupId
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.EntryProgressState
import tachiyomi.domain.entry.model.headline
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.time.Clock

@Composable
internal fun VideoPlayerEpisodesDrawer(
    visible: Boolean,
    episodeListItems: List<VideoPlayerEpisodeListEntry>,
    expandedMemberIds: Set<Long>,
    expandedGroupIds: Set<ChapterGroupId>,
    currentEpisodeId: Long,
    /** The episode opening over [currentEpisodeId], marked as such; until it plays or fails no episode can be picked. */
    openingEpisodeId: Long?,
    playbackStateByEpisodeId: Map<Long, EntryProgressState>,
    sourceAvailable: Boolean,
    onEpisodeClick: (EntryChapter) -> Unit,
    /** Opens the page of an episode locked at its source; null where there's no web view, leaving its row disabled. */
    onLockedEpisodeClick: ((EntryChapter) -> Unit)?,
    onMemberClick: (Long) -> Unit,
    onGroupClick: (ChapterGroupId) -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Locks are read as of the list given, which the player rebuilds as episodes change
    val lockTime = remember(episodeListItems) { Clock.System.now().toEpochMilliseconds() }
    val shownItems = remember(episodeListItems, expandedMemberIds, expandedGroupIds) {
        episodeListItems.withoutCollapsedSections(expandedMemberIds, expandedGroupIds)
    }
    val currentEpisodeIndex = shownItems.indexOfFirst { entry ->
        (entry as? VideoPlayerEpisodeListEntry.Item)?.episode?.id == currentEpisodeId
    }
    // When the playing episode opens its member or group, the headers right above it stay in view to name it
    val namingHeadersIndex = (currentEpisodeIndex downTo 1)
        .firstOrNull { shownItems[it - 1] is VideoPlayerEpisodeListEntry.Item }
        ?: 0

    OverlayListDrawer(
        visible = visible,
        title = stringResource(MR.strings.episodes),
        icon = MaterialSymbols.AutoMirroredRoundedFilled.ViewList,
        closeDescription = stringResource(MR.strings.action_close),
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        drawerModifier = Modifier.videoPlayerSafeContentPadding(includeTop = true, includeBottom = true),
    ) {
        // Held by the drawer's content, so each opening lays the list out afresh before it is scrolled
        val listState = rememberLazyListState()
        LaunchedEffect(currentEpisodeId, episodeListItems) {
            if (currentEpisodeIndex >= 0) {
                listState.scrollToItemInMiddle(currentEpisodeIndex, keptFrom = namingHeadersIndex)
            }
        }
        RowList(
            modifier = Modifier.fillMaxSize(),
            fastScroll = true,
            state = listState,
            contentPadding = PaddingValues(bottom = KatariTheme.spacing.m),
        ) {
            videoPlayerEpisodeItems(
                episodeListItems = shownItems,
                expandedMemberIds = expandedMemberIds,
                expandedGroupIds = expandedGroupIds,
                currentEpisodeId = currentEpisodeId,
                openingEpisodeId = openingEpisodeId,
                playbackStateByEpisodeId = playbackStateByEpisodeId,
                sourceAvailable = sourceAvailable,
                lockTime = lockTime,
                onEpisodeClick = onEpisodeClick,
                onLockedEpisodeClick = onLockedEpisodeClick,
                onMemberClick = onMemberClick,
                onGroupClick = onGroupClick,
            )
        }
    }
}

private fun LazyListScope.videoPlayerEpisodeItems(
    episodeListItems: List<VideoPlayerEpisodeListEntry>,
    expandedMemberIds: Set<Long>,
    expandedGroupIds: Set<ChapterGroupId>,
    currentEpisodeId: Long,
    openingEpisodeId: Long?,
    playbackStateByEpisodeId: Map<Long, EntryProgressState>,
    sourceAvailable: Boolean,
    lockTime: Long,
    onEpisodeClick: (EntryChapter) -> Unit,
    onLockedEpisodeClick: ((EntryChapter) -> Unit)?,
    onMemberClick: (Long) -> Unit,
    onGroupClick: (ChapterGroupId) -> Unit,
) {
    if (episodeListItems.isEmpty()) {
        item { RowGroupNote(stringResource(MR.strings.anime_no_episodes)) }
        return
    }
    // Runs of episodes between member headers, and group headers outside a merge, are each a card; a merged member's
    // group headers are rows of its card.
    val positions = RowGroupPosition.ofRuns(episodeListItems) {
        it is VideoPlayerEpisodeListEntry.Item || (it is VideoPlayerEpisodeListEntry.GroupHeader && it.nested)
    }
    val inCurrentCard = RowGroupPosition.cardsHolding(positions) { index ->
        (episodeListItems[index] as? VideoPlayerEpisodeListEntry.Item)?.episode?.id == currentEpisodeId
    }
    itemsIndexed(
        items = episodeListItems,
        key = { _, entry ->
            when (entry) {
                is VideoPlayerEpisodeListEntry.Item -> "episode-${entry.episode.id}"
                is VideoPlayerEpisodeListEntry.MemberHeader -> "member-${entry.animeId}"
                is VideoPlayerEpisodeListEntry.GroupHeader ->
                    "group-${entry.group.entryId}-${entry.group.storedKey}"
            }
        },
    ) { index, entry ->
        when (entry) {
            is VideoPlayerEpisodeListEntry.MemberHeader -> {
                CollapsibleRowGroupHeader(
                    title = entry.title,
                    summary = episodeSummary(entry.sourceName, entry.episodeCount, entry.unwatchedCount),
                    expanded = entry.animeId in expandedMemberIds,
                    onClick = { onMemberClick(entry.animeId) },
                )
            }
            is VideoPlayerEpisodeListEntry.GroupHeader -> {
                val title =
                    entry.title?.let { chapterGroupTitle(it) }
                        ?: stringResource(MR.strings.chapter_group_other_episodes)
                val summary = if (entry.episodeCount == 0) {
                    stringResource(MR.strings.chapter_group_no_episodes_yet)
                } else {
                    episodeSummary(sourceName = null, entry.episodeCount, entry.unwatchedCount)
                }
                val expanded = entry.group in expandedGroupIds
                if (entry.nested) {
                    RowGroupItem(
                        position = positions[index] ?: RowGroupPosition.Alone,
                        inSelectedCard = inCurrentCard[index],
                    ) {
                        CollapsibleRowGroupSubheader(title, summary, expanded, onClick = { onGroupClick(entry.group) })
                    }
                } else {
                    CollapsibleRowGroupHeader(title, summary, expanded, onClick = { onGroupClick(entry.group) })
                }
            }
            is VideoPlayerEpisodeListEntry.Item -> {
                val episode = entry.episode
                val selected = episode.id == currentEpisodeId
                RowGroupItem(
                    position = positions[index] ?: RowGroupPosition.Alone,
                    selected = selected,
                    inSelectedCard = inCurrentCard[index],
                ) {
                    val lock = chapterLock(episode.access, lockTime).takeUnless { selected }
                    val onClick = if (lock == null) onEpisodeClick else onLockedEpisodeClick
                    VideoPlayerEpisodeRow(
                        episode = episode,
                        language = entry.language,
                        playbackState = playbackStateByEpisodeId[episode.id],
                        placeMs = playbackStateByEpisodeId[episode.id]?.placeIn(playbackStateByEpisodeId.values) ?: 0L,
                        opening = episode.id == openingEpisodeId,
                        enabled = openingEpisodeId == null && onClick != null,
                        lock = lock,
                        onClick = { onClick?.invoke(episode) },
                    )
                }
            }
        }
    }
}

@Composable
private fun episodeSummary(sourceName: String?, episodeCount: Int, unwatchedCount: Int): String {
    return listOfNotNull(
        sourceName,
        pluralStringResource(MR.plurals.anime_num_episodes, episodeCount, episodeCount),
        unwatchedCount.takeIf { it > 0 }?.let {
            stringResource(
                MR.strings.name_value,
                stringResource(MR.strings.action_filter_unwatched),
                it,
            )
        },
    ).joinToString(" · ")
}

/** Drops the episodes listed under collapsed member headers, and under collapsed group headers within a member. */
private fun List<VideoPlayerEpisodeListEntry>.withoutCollapsedSections(
    expandedMemberIds: Set<Long>,
    expandedGroupIds: Set<ChapterGroupId>,
): List<VideoPlayerEpisodeListEntry> {
    var inCollapsedMember = false
    var inCollapsedGroup = false
    return filter { entry ->
        when (entry) {
            is VideoPlayerEpisodeListEntry.MemberHeader -> {
                inCollapsedMember = entry.animeId !in expandedMemberIds
                inCollapsedGroup = false
                true
            }
            is VideoPlayerEpisodeListEntry.GroupHeader -> {
                inCollapsedGroup = entry.group !in expandedGroupIds
                !inCollapsedMember
            }
            is VideoPlayerEpisodeListEntry.Item -> !inCollapsedMember && !inCollapsedGroup
        }
    }
}

/** The row slice's fill marks the episode playing, so the row itself doesn't fill again. */
@Composable
private fun VideoPlayerEpisodeRow(
    episode: EntryChapter,
    language: String?,
    playbackState: EntryProgressState?,
    placeMs: Long,
    opening: Boolean,
    enabled: Boolean,
    lock: ChapterLock?,
    onClick: () -> Unit,
) {
    val progress = playbackState?.let { episodeProgress(placeMs, it.durationMs) }
    val headline = remember(episode) { episode.headline }
    ChapterRow(
        title = headline.title.ifBlank { episode.url },
        number = headline.number,
        read = episode.read || playbackState?.completed == true,
        bookmark = episode.bookmark,
        stateLabels = ChapterStateLabels(
            read = stringResource(MR.strings.state_watched),
            unread = stringResource(MR.strings.action_filter_unwatched),
        ),
        onClick = onClick,
        progress = progress?.let {
            pluralStringResource(MR.plurals.anime_episode_minutes_left, it.minutesLeft, it.minutesLeft)
        },
        progressFraction = progress?.fraction,
        language = language,
        enabled = enabled,
        lock = lock,
        note = episode.note,
        trailing = if (opening) {
            {
                LoadingIndicator(modifier = Modifier.size(KatariTheme.sizes.iconSmall), tone = ContentTone.Primary)
                Text(
                    text = stringResource(MR.strings.anime_playback_episode_opening),
                    role = TextRole.Supporting,
                    tone = ContentTone.Primary,
                )
            }
        } else {
            null
        },
    )
}

private class EpisodeProgress(val fraction: Float, val minutesLeft: Int)

private fun episodeProgress(placeMs: Long, durationMs: Long): EpisodeProgress? {
    if (durationMs <= 0L || placeMs <= 0L) return null
    val remainingMs = (durationMs - placeMs).coerceAtLeast(0L)
    return EpisodeProgress(
        fraction = (placeMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f),
        // Rounded up, so the last seconds of an episode still read "1 min left" rather than 0.
        minutesLeft = ((remainingMs + MS_PER_MINUTE - 1) / MS_PER_MINUTE).toInt().coerceAtLeast(1),
    )
}

private const val MS_PER_MINUTE = 60_000L

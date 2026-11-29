package eu.kanade.tachiyomi.ui.video.player.components

import androidx.compose.runtime.Composable
import app.katari.entry.interactions.anime.introtimes.IntroTimesAsked
import app.katari.entry.interactions.anime.introtimes.IntroTimesResult
import app.katari.entry.interactions.anime.introtimes.IntroTimesService
import app.katari.entry.interactions.anime.introtimes.OnlineMarker
import app.katari.entry.interactions.anime.introtimes.keptOut
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonSize
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.control.MediaMarkedSpan
import app.katari.presentation.kit.control.MediaMarksLine
import app.katari.presentation.kit.list.ControlRow
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.progress.CircularProgressIndicator
import app.katari.presentation.kit.progress.ProgressSize
import app.katari.presentation.kit.surface.StatusPill
import app.katari.presentation.kit.surface.StatusTone
import eu.kanade.tachiyomi.source.entry.PlaybackMarker
import eu.kanade.tachiyomi.ui.video.player.introtimes.VideoPlayerIntroTimesState
import eu.kanade.tachiyomi.ui.video.player.introtimes.VideoPlayerServiceTimes
import eu.kanade.tachiyomi.ui.video.player.introtimes.label
import eu.kanade.tachiyomi.ui.video.player.markers.VideoPlayerChapterName
import tachiyomi.domain.entry.model.IntroTimesSeries
import tachiyomi.domain.entry.model.TheIntroDbMedia
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Where the playing episode's times stand with each service turned on, on their own page: a row per service with
 * whether its times are in use, the parts it found with their times and where they fall in the episode, what it
 * matched and which episode of that it asked for, and the action that fixes it.
 */
@Composable
internal fun VideoPlayerIntroTimesRows(
    state: VideoPlayerIntroTimesState,
    onChange: (IntroTimesService) -> Unit,
    onRetry: (IntroTimesService) -> Unit,
) {
    val describeSeries: @Composable (IntroTimesSeries) -> String = { matchedTo(it.title, it.year) }
    val describeMedia: @Composable (TheIntroDbMedia) -> String = { matchedTo(it.title, it.year) }
    RowGroup {
        state.aniSkip?.let { times ->
            row { ServiceRow(IntroTimesService.ANISKIP, times, state, describeSeries, onChange, onRetry) }
        }
        state.theIntroDb?.let { times ->
            row { ServiceRow(IntroTimesService.THEINTRODB, times, state, describeMedia, onChange, onRetry) }
        }
        state.introDb?.let { times ->
            row { ServiceRow(IntroTimesService.INTRODB, times, state, describeMedia, onChange, onRetry) }
        }
    }
}

@Composable
private fun <M> ServiceRow(
    service: IntroTimesService,
    times: VideoPlayerServiceTimes<M>,
    state: VideoPlayerIntroTimesState,
    describe: @Composable (M) -> String,
    onChange: (IntroTimesService) -> Unit,
    onRetry: (IntroTimesService) -> Unit,
) {
    val used = state.markers
    val result = (times as? VideoPlayerServiceTimes.Done)?.result
    if (result == null) {
        SettingsRow(
            title = stringResource(service.label),
            subtitle = stringResource(MR.strings.anime_intro_times_looking),
            trailing = { CircularProgressIndicator(size = ProgressSize.Inline) },
        )
        return
    }
    val change: @Composable () -> Unit = {
        RowAction(stringResource(MR.strings.anime_intro_times_change)) { onChange(service) }
    }
    val inUse = used.any { it.service == service }
    SettingsRow(
        title = stringResource(service.label),
        subtitle = stateLines(service, result, used, describe).joinToString("\n"),
        titleSuffix = if (inUse) {
            { StatusPill(stringResource(MR.strings.anime_intro_times_in_use), StatusTone.Ready) }
        } else {
            null
        },
        trailing = when (result) {
            is IntroTimesResult.NoMatch -> {
                { RowAction(stringResource(MR.strings.anime_intro_times_find)) { onChange(service) } }
            }
            is IntroTimesResult.NoSuchEpisode -> {
                { RowAction(stringResource(MR.strings.anime_intro_times_fix)) { onChange(service) } }
            }
            is IntroTimesResult.Failed -> {
                { RowAction(stringResource(MR.strings.action_retry)) { onRetry(service) } }
            }
            else -> change
        },
    )
    val found = (result as? IntroTimesResult.Found)?.markers.orEmpty()
    if (found.isNotEmpty() && state.lengthMs > 0L) {
        val span = { marker: PlaybackMarker ->
            MediaMarkedSpan(
                start = marker.startMs.toFloat() / state.lengthMs,
                end = marker.endMs.toFloat() / state.lengthMs,
            )
        }
        val (kept, setAside) = found.partition { used.keptOut(it, service) == null }
        ControlRow { MediaMarksLine(spans = kept.map(span), setAside = setAside.map(span)) }
    }
}

/**
 * The parts the player goes by and the service each came from, such as "Intro from AniSkip · Credits from IntroDB", for
 * the row under the skip choice that opens [VideoPlayerIntroTimesRows]; while there are none, whether services are
 * still asked, one failed, or none has times.
 */
@Composable
internal fun introTimesSummary(state: VideoPlayerIntroTimesState): String {
    val parts = state.markers
        .sortedBy { it.marker.startMs }
        .map { VideoPlayerChapterName.Marker(it.marker.kind).text() to it.service }
        .distinct()
        .map { (part, service) ->
            stringResource(MR.strings.anime_intro_times_part_from, part, stringResource(service.label))
        }
    if (parts.isNotEmpty()) return parts.joinToString(" · ")
    val times = listOfNotNull(state.aniSkip, state.theIntroDb, state.introDb)
    return stringResource(
        when {
            times.any { it is VideoPlayerServiceTimes.Looking } -> MR.strings.anime_intro_times_looking
            times.any { (it as? VideoPlayerServiceTimes.Done)?.result is IntroTimesResult.Failed } ->
                MR.strings.anime_intro_times_unreachable
            else -> MR.strings.anime_intro_times_none_for_episode
        },
    )
}

/** What [result] says, most important first: where the times stand, then what was matched or why. */
@Composable
private fun <M> stateLines(
    service: IntroTimesService,
    result: IntroTimesResult<M>,
    used: List<OnlineMarker>,
    describe: @Composable (M) -> String,
): List<String> = when (result) {
    is IntroTimesResult.Found -> listOf(
        foundLine(service, result.markers, used),
        matchLine(describe(result.match), result.asked),
    )
    is IntroTimesResult.NoSuchEpisode -> listOf(
        stringResource(MR.strings.anime_intro_times_no_such_episode),
        matchLine(describe(result.match), result.asked),
    )
    is IntroTimesResult.Unnumbered -> listOf(
        stringResource(MR.strings.anime_intro_times_none_for_unnumbered),
        describe(result.match),
    )
    is IntroTimesResult.NoMatch -> listOf(
        stringResource(MR.strings.anime_intro_times_no_series),
        stringResource(MR.strings.anime_intro_times_searched_for, result.title),
    )
    IntroTimesResult.TurnedOff -> listOf(
        stringResource(MR.strings.anime_intro_times_turned_off),
        stringResource(MR.strings.anime_intro_times_turned_off_summary),
    )
    is IntroTimesResult.Failed -> listOf(
        stringResource(MR.strings.anime_intro_times_unreachable),
        when {
            result.failure.reached -> stringResource(
                MR.strings.anime_intro_times_service_failing,
                result.failure.service,
            )
            else -> stringResource(MR.strings.anime_intro_times_unreachable_summary)
        },
    )
}

/**
 * The parts a service found, in order, each with its times, or with the service whose times are used for it instead,
 * such as "Intro: AniSkip’s used · Credits 22:22 – 23:40".
 */
@Composable
private fun foundLine(service: IntroTimesService, found: List<PlaybackMarker>, used: List<OnlineMarker>): String {
    if (found.isEmpty()) return stringResource(MR.strings.anime_intro_times_none_for_episode)
    return found.sortedBy(PlaybackMarker::startMs).map { marker ->
        val keptOut = used.keptOut(marker, service)
        when (keptOut) {
            null -> markerRange(marker)
            else -> stringResource(
                MR.strings.anime_intro_times_part_kept_out,
                VideoPlayerChapterName.Marker(marker.kind).text(),
                stringResource(keptOut.service.label),
            )
        }
    }.joinToString(" · ")
}

/**
 * What was matched and the episode that was asked for, with the season it fell in when that is a series of its own; a
 * film is asked for whole, so [asked] is null.
 */
@Composable
private fun matchLine(matched: String, asked: IntroTimesAsked?): String {
    val episode = when {
        asked == null -> return matched
        asked.season == null -> stringResource(MR.strings.anime_intro_times_episode_number, asked.episode)
        else -> stringResource(MR.strings.anime_intro_times_asked_season_episode, asked.season, asked.episode)
    }
    return listOfNotNull(matched, asked.series, episode).joinToString(" · ")
}

@Composable
private fun matchedTo(title: String, year: Int?): String =
    // A title that tells remakes apart by the year, as in "Fairy Tail (2018)", says it already.
    year?.takeIf { it.toString() !in title }?.let { stringResource(MR.strings.anime_intro_times_matched, title, it) }
        ?: stringResource(MR.strings.anime_intro_times_matched_no_year, title)

@Composable
private fun RowAction(label: String, onClick: () -> Unit) {
    Button(label = label, onClick = onClick, style = ButtonStyle.Text, size = ButtonSize.Small)
}

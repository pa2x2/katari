package eu.kanade.tachiyomi.ui.video.player.components

import androidx.compose.runtime.Composable
import app.katari.entry.interactions.anime.introtimes.IntroTimesAsked
import app.katari.entry.interactions.anime.introtimes.IntroTimesResult
import app.katari.entry.interactions.anime.introtimes.IntroTimesService
import app.katari.entry.interactions.anime.introtimes.OnlineMarker
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonSize
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.control.MediaMarkSwatch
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
import eu.kanade.tachiyomi.ui.video.player.introtimes.markSource
import eu.kanade.tachiyomi.ui.video.player.markers.VideoPlayerChapterName
import tachiyomi.domain.entry.model.IntroTimesSeries
import tachiyomi.domain.entry.model.TheIntroDbMedia
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Where the playing episode's times stand with each service turned on, on their own page: a row per service with
 * the colour its spans take on the timeline, whether its times are in use, what it matched and which episode of that it
 * asked for, and the action that fixes it.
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
            row { ServiceRow(IntroTimesService.ANISKIP, times, state.markers, describeSeries, onChange, onRetry) }
        }
        state.theIntroDb?.let { times ->
            row { ServiceRow(IntroTimesService.THEINTRODB, times, state.markers, describeMedia, onChange, onRetry) }
        }
        state.introDb?.let { times ->
            row { ServiceRow(IntroTimesService.INTRODB, times, state.markers, describeMedia, onChange, onRetry) }
        }
    }
}

@Composable
private fun <M> ServiceRow(
    service: IntroTimesService,
    times: VideoPlayerServiceTimes<M>,
    used: List<OnlineMarker>,
    describe: @Composable (M) -> String,
    onChange: (IntroTimesService) -> Unit,
    onRetry: (IntroTimesService) -> Unit,
) {
    val swatch: @Composable () -> Unit = { MediaMarkSwatch(service.markSource) }
    val result = (times as? VideoPlayerServiceTimes.Done)?.result
    if (result == null) {
        SettingsRow(
            title = stringResource(service.label),
            subtitle = stringResource(MR.strings.anime_intro_times_looking),
            leading = swatch,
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
        leading = swatch,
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
}

/**
 * Where the playing episode's times stand with each service turned on, a line each, for the row under the skip choice
 * that opens [VideoPlayerIntroTimesRows].
 */
@Composable
internal fun introTimesSummary(state: VideoPlayerIntroTimesState): String {
    val describeSeries: @Composable (IntroTimesSeries) -> String = { matchedTo(it.title, it.year) }
    val describeMedia: @Composable (TheIntroDbMedia) -> String = { matchedTo(it.title, it.year) }
    val lines = buildList {
        state.aniSkip?.let { add(serviceSummary(IntroTimesService.ANISKIP, it, state.markers, describeSeries)) }
        state.theIntroDb?.let { add(serviceSummary(IntroTimesService.THEINTRODB, it, state.markers, describeMedia)) }
        state.introDb?.let { add(serviceSummary(IntroTimesService.INTRODB, it, state.markers, describeMedia)) }
    }
    return lines.joinToString("\n")
}

@Composable
private fun <M> serviceSummary(
    service: IntroTimesService,
    times: VideoPlayerServiceTimes<M>,
    used: List<OnlineMarker>,
    describe: @Composable (M) -> String,
): String = stringResource(
    MR.strings.anime_intro_times_service_state,
    stringResource(service.label),
    stateLines(service, (times as? VideoPlayerServiceTimes.Done)?.result, used, describe).first(),
)

/** What [result] says, most important first: where the times stand, then what was matched or why. Null is a lookup. */
@Composable
private fun <M> stateLines(
    service: IntroTimesService,
    result: IntroTimesResult<M>?,
    used: List<OnlineMarker>,
    describe: @Composable (M) -> String,
): List<String> = when (result) {
    null -> listOf(stringResource(MR.strings.anime_intro_times_looking))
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

/** What a service's times for the episode come to: all of them used, some, or none because another's win. */
@Composable
private fun foundLine(service: IntroTimesService, found: List<PlaybackMarker>, used: List<OnlineMarker>): String {
    if (found.isEmpty()) return stringResource(MR.strings.anime_intro_times_none_for_episode)
    val own = used.filter { it.service == service }
    return when {
        own.size == found.size -> stringResource(MR.strings.anime_intro_times_found)
        own.isNotEmpty() -> stringResource(
            MR.strings.anime_intro_times_partly_used,
            own.map { it.marker.kind }.distinct().map { VideoPlayerChapterName.Marker(it).text() }.joinToString(),
        )
        else -> stringResource(
            MR.strings.anime_intro_times_used_instead,
            stringResource((used.firstOrNull()?.service ?: service).label),
        )
    }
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

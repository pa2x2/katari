package eu.kanade.tachiyomi.ui.video.player.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalUriHandler
import app.katari.entry.interactions.anime.addedsubtitle.AddedSubtitleTrack
import app.katari.entry.interactions.anime.mediamatch.MediaMatchResult
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Add
import app.katari.language.api.name.displayName
import app.katari.language.api.tag.LanguageTag
import app.katari.presentation.kit.chip.AssistChip
import app.katari.presentation.kit.chip.FilterChip
import app.katari.presentation.kit.content.Badge
import app.katari.presentation.kit.content.BadgeGroup
import app.katari.presentation.kit.content.BadgeTone
import app.katari.presentation.kit.layout.RowListScope
import app.katari.presentation.kit.list.ChipsRow
import app.katari.presentation.kit.list.RowGroupAction
import app.katari.presentation.kit.list.RowGroupHeader
import app.katari.presentation.kit.list.RowGroupItem
import app.katari.presentation.kit.list.RowGroupPosition
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.list.rowGroupItems
import app.katari.presentation.kit.progress.CircularProgressIndicator
import app.katari.presentation.kit.progress.ProgressSize
import app.katari.presentation.kit.sheet.ViewerSettingsSubpage
import app.katari.presentation.kit.surface.NoticeCard
import app.katari.presentation.kit.surface.NoticeTone
import app.katari.presentation.kit.surface.StatusPill
import app.katari.presentation.kit.surface.StatusTone
import app.katari.subtitlesearch.api.account.SubtitleAccountState
import app.katari.subtitlesearch.api.search.FoundSubtitle
import app.katari.subtitlesearch.api.search.SubtitleSearchResult
import app.katari.subtitlesearch.api.search.SubtitleTarget
import app.katari.subtitlesearch.api.service.SubtitleService
import app.katari.subtitlesearch.api.service.SubtitleServiceId
import app.katari.subtitlesearch.ui.language.SubtitleLanguagesDialog
import eu.kanade.tachiyomi.ui.video.player.onlinesubtitles.VideoPlayerOnlineSubtitlesState
import eu.kanade.tachiyomi.ui.video.player.onlinesubtitles.VideoPlayerSubtitlePick
import eu.kanade.tachiyomi.ui.video.player.onlinesubtitles.VideoPlayerSubtitleResults
import eu.kanade.tachiyomi.ui.video.player.onlinesubtitles.addedKey
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import java.text.NumberFormat
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.time.Instant
import kotlin.time.toJavaInstant

/**
 * What the online subtitle search page acts on, apart from the search itself.
 *
 * @property playingKey the key of the subtitle playing, which its result and added row mark.
 * @property onAdjustTiming closes the settings for the timing bar of the subtitle playing.
 * @property onChangeMatch opens the page where the episode's series match is changed.
 * @property onAccount opens the sign-in page of a service's account.
 */
internal class VideoPlayerOnlineSubtitlesActions(
    val playingKey: String?,
    val onPick: (FoundSubtitle) -> Unit,
    val onRemove: (AddedSubtitleTrack) -> Unit,
    val onToggleLanguage: (LanguageTag) -> Unit,
    val onSetLanguages: (Set<LanguageTag>) -> Unit,
    val onRetry: () -> Unit,
    val onAdjustTiming: () -> Unit,
    val onChangeMatch: () -> Unit,
    val onAccount: (SubtitleService) -> Unit,
)

/**
 * The page of the player's settings that finds subtitles for the playing episode online: what it searched for with the
 * way to change it, each service's downloads left today, the subtitles added to the episode, the languages searched
 * in, and the results by language, most downloaded first, each added and played when picked.
 */
@Composable
internal fun videoPlayerOnlineSubtitlesPage(
    state: VideoPlayerOnlineSubtitlesState,
    services: List<SubtitleService>,
    offeredLanguages: List<LanguageTag>,
    actions: VideoPlayerOnlineSubtitlesActions,
    onBack: () -> Unit,
): ViewerSettingsSubpage = ViewerSettingsSubpage(
    title = stringResource(MR.strings.subtitle_search_title),
    onBack = onBack,
) {
    var choosingLanguages by rememberSaveable { mutableStateOf(false) }
    val accounts = services.associateWith { service ->
        service.account?.state?.collectAsState()?.value ?: SubtitleAccountState.Unavailable
    }
    val downloads = services.associateWith { it.downloads.collectAsState().value }
    val uriHandler = LocalUriHandler.current
    val labels = OnlineSubtitleLabels(
        searchedFor = searchedFor(state),
        languageNames = state.languages.associateWith { it.displayName() },
        downloadCount = { count -> downloadCount(count) },
        resetTime = { instant -> instant?.let { timeOfDay(it) } },
    )
    VideoPlayerMatchList {
        item(key = MATCH_ITEM) { MatchRow(state, labels.searchedFor, actions) }
        services.forEach { service ->
            val left = downloads[service]
            val account = accounts.getValue(service)
            item(key = "$QUOTA_ITEM${service.id.value}") {
                QuotaRow(service, account, left?.perDay, left?.left, actions)
            }
            if (left?.left == 0) {
                item(key = "$NOTICE_ITEM${service.id.value}") {
                    val canSignIn = account == SubtitleAccountState.SignedOut
                    NoticeCard(
                        text = listOfNotNull(
                            labels.resetTime(left.resetsAt)?.let {
                                stringResource(MR.strings.subtitle_search_none_left_until, it)
                            } ?: stringResource(MR.strings.subtitle_search_none_left),
                            stringResource(MR.strings.subtitle_search_none_left_sign_in).takeIf { canSignIn },
                        ).joinToString(" "),
                        tone = NoticeTone.Warning,
                        actionLabel = stringResource(MR.strings.subtitle_search_sign_in).takeIf { canSignIn },
                        onAction = { actions.onAccount(service) },
                    )
                }
            }
        }
        added(state, actions)
        item(key = LANGUAGES_ITEM) {
            ChipsRow(title = stringResource(MR.strings.subtitle_search_languages)) {
                state.languages.forEach { language ->
                    FilterChip(
                        label = labels.languageNames.getValue(language),
                        selected = language !in state.leftOut,
                        onClick = { actions.onToggleLanguage(language) },
                    )
                }
                AssistChip(
                    label = stringResource(MR.strings.subtitle_search_add_language),
                    onClick = { choosingLanguages = true },
                    icon = MaterialSymbols.Rounded.Add,
                )
            }
        }
        // Nothing can be downloaded while a service has none left today, so its results only show what there is.
        val usable = services.filter { downloads[it]?.left != 0 }.mapTo(HashSet()) { it.id }
        results(state, services, usable, labels, actions) { choosingLanguages = true }
        services.forEach { service ->
            item(key = "$CREDIT_ITEM${service.id.value}") {
                RowGroupAction(
                    label = stringResource(MR.strings.subtitle_search_credit, service.credit.name),
                    onClick = { uriHandler.openUri(service.credit.url) },
                )
            }
        }
    }
    if (choosingLanguages) {
        SubtitleLanguagesDialog(
            languages = state.languages,
            offered = offeredLanguages,
            onDismissRequest = { choosingLanguages = false },
            onDone = { picked ->
                actions.onSetLanguages(picked)
                choosingLanguages = false
            },
        )
    }
}

/** What the page's rows say over and over, worked out once. */
private class OnlineSubtitleLabels(
    val searchedFor: String?,
    val languageNames: Map<LanguageTag, String>,
    val downloadCount: @Composable (Int) -> String,
    val resetTime: (Instant?) -> String?,
)

/** What the search is for, such as "Season 1, episode 20", while a series is matched; null otherwise. */
@Composable
private fun searchedFor(state: VideoPlayerOnlineSubtitlesState): String? {
    val target = state.matched?.target ?: return null
    return when (target) {
        is SubtitleTarget.Matched -> when (val episode = target.episode) {
            null -> stringResource(MR.strings.anime_intro_times_kind_film)
            else -> when (val season = episode.season) {
                null -> stringResource(MR.strings.anime_intro_times_episode_number, episode.number)
                else -> stringResource(MR.strings.anime_intro_times_asked_season_episode, season, episode.number)
            }
        }
        is SubtitleTarget.Titled -> when (val episode = target.episode) {
            null -> stringResource(MR.strings.subtitle_search_searched_by_title, target.title)
            else -> stringResource(MR.strings.subtitle_search_searched_by_title_episode, target.title, episode)
        }
    }
}

/** The series or film the search goes by, with Change; without one, the title it searched by, with Find. */
@Composable
private fun MatchRow(
    state: VideoPlayerOnlineSubtitlesState,
    searchedFor: String?,
    actions: VideoPlayerOnlineSubtitlesActions,
) {
    val matched = state.matched
    val media = (matched?.match as? MediaMatchResult.Found)?.media
    RowGroupItem(position = RowGroupPosition.of(0, 1)) {
        when {
            state.episode == null && matched == null && state.results !is VideoPlayerSubtitleResults.Answered ->
                SettingsRow(
                    title = stringResource(MR.strings.anime_intro_times_looking),
                    trailing = { CircularProgressIndicator(size = ProgressSize.Inline) },
                )
            matched == null -> SettingsRow(
                title = state.episode?.scope?.title.orEmpty(),
                subtitle = stringResource(MR.strings.anime_intro_times_looking),
                trailing = { CircularProgressIndicator(size = ProgressSize.Inline) },
            )
            media != null -> SettingsRow(
                title = listOfNotNull(media.title, media.year?.toString()).joinToString(" · "),
                subtitle = when (matched.target) {
                    is SubtitleTarget.Titled -> stringResource(MR.strings.subtitle_search_unnumbered)
                    is SubtitleTarget.Matched -> searchedFor
                },
                trailing = {
                    VideoPlayerRowButton(stringResource(MR.strings.anime_intro_times_change), actions.onChangeMatch)
                },
            )
            else -> SettingsRow(
                title = stringResource(MR.strings.subtitle_search_no_series),
                subtitle = searchedFor,
                trailing = {
                    VideoPlayerRowButton(stringResource(MR.strings.anime_intro_times_find), actions.onChangeMatch)
                },
            )
        }
    }
}

/** How many downloads [service] has left today, or allows a day before it said, and the way to its account. */
@Composable
private fun QuotaRow(
    service: SubtitleService,
    account: SubtitleAccountState,
    perDay: Int?,
    left: Int?,
    actions: VideoPlayerOnlineSubtitlesActions,
) {
    val signedIn = account as? SubtitleAccountState.SignedIn
    val count = when {
        perDay == null -> null
        left == null && signedIn == null ->
            pluralStringResource(MR.plurals.subtitle_search_downloads_a_day_anonymous, perDay, perDay)
        left == null -> pluralStringResource(MR.plurals.subtitle_search_downloads_a_day, perDay, perDay)
        signedIn == null -> pluralStringResource(
            MR.plurals.subtitle_search_downloads_left_anonymous,
            left,
            left,
            perDay,
        )
        else -> pluralStringResource(MR.plurals.subtitle_search_downloads_left, left, left, perDay)
    }
    RowGroupItem(position = RowGroupPosition.of(0, 1)) {
        SettingsRow(
            title = service.name,
            subtitle = listOfNotNull(
                signedIn?.let { stringResource(MR.strings.subtitle_search_signed_in_as, it.username) },
                count,
            ).joinToString(" · ").ifEmpty { null },
            trailing = when (account) {
                SubtitleAccountState.Unavailable -> null
                SubtitleAccountState.SignedOut -> {
                    {
                        VideoPlayerRowButton(stringResource(MR.strings.subtitle_search_sign_in)) {
                            actions.onAccount(service)
                        }
                    }
                }
                is SubtitleAccountState.SignedIn -> {
                    {
                        VideoPlayerRowButton(stringResource(MR.strings.subtitle_search_account)) {
                            actions.onAccount(service)
                        }
                    }
                }
            },
        )
    }
}

/** The subtitles added to the episode, each with Remove. */
private fun RowListScope.added(
    state: VideoPlayerOnlineSubtitlesState,
    actions: VideoPlayerOnlineSubtitlesActions,
) {
    if (state.added.isEmpty()) return
    item(key = ADDED_HEADER_ITEM) { RowGroupHeader(stringResource(MR.strings.subtitle_search_added_group)) }
    rowGroupItems(state.added, key = { "$ADDED_ITEM${it.row.id}" }) { added ->
        SettingsRow(
            title = added.row.release,
            subtitle = listOfNotNull(
                added.subtitle.label,
                stringResource(MR.strings.subtitle_search_playing).takeIf { added.subtitle.key == actions.playingKey },
            ).joinToString(" · "),
            trailing = { VideoPlayerRowButton(stringResource(MR.strings.action_remove)) { actions.onRemove(added) } },
        )
    }
}

/** The results by language in the order the languages are listed, most downloaded first, or why there are none. */
private fun RowListScope.results(
    state: VideoPlayerOnlineSubtitlesState,
    services: List<SubtitleService>,
    usable: Set<SubtitleServiceId>,
    labels: OnlineSubtitleLabels,
    actions: VideoPlayerOnlineSubtitlesActions,
    onAddLanguage: () -> Unit,
) {
    val answered = (state.results as? VideoPlayerSubtitleResults.Answered)?.results
    if (answered == null) {
        item(key = STATUS_ITEM) {
            RowGroupItem(position = RowGroupPosition.of(0, 1)) {
                SettingsRow(
                    title = stringResource(
                        MR.strings.subtitle_search_searching,
                        services.joinToString(", ") { it.name },
                    ),
                    trailing = { CircularProgressIndicator(size = ProgressSize.Inline) },
                )
            }
        }
        return
    }
    val failed = answered.filterIsInstance<SubtitleSearchResult.Failed>()
    failed.forEach { failure ->
        val name = services.firstOrNull { it.id == failure.service }?.name.orEmpty()
        item(key = "$FAILED_ITEM${failure.service.value}") {
            RowGroupItem(position = RowGroupPosition.of(0, 1)) {
                SettingsRow(
                    title = if (failure.reached) {
                        stringResource(MR.strings.subtitle_search_service_failing, name)
                    } else {
                        stringResource(MR.strings.subtitle_search_unreachable)
                    },
                    subtitle = if (failure.reached) {
                        stringResource(MR.strings.subtitle_search_service_failing_summary)
                    } else {
                        stringResource(MR.strings.subtitle_search_unreachable_summary)
                    },
                    trailing = { VideoPlayerRowButton(stringResource(MR.strings.action_retry), actions.onRetry) },
                )
            }
        }
    }
    val found = answered.filterIsInstance<SubtitleSearchResult.Found>().flatMap { it.subtitles }
    if (found.isEmpty() && failed.isEmpty()) {
        item(key = STATUS_ITEM) {
            RowGroupItem(position = RowGroupPosition.of(0, 1)) {
                SettingsRow(
                    title = when {
                        state.searchedLanguages.isEmpty() -> stringResource(MR.strings.subtitle_search_no_language)
                        else -> stringResource(
                            MR.strings.subtitle_search_nothing,
                            state.searchedLanguages.joinToString(", ") { labels.languageNames.getValue(it) },
                        )
                    },
                    subtitle = labels.searchedFor,
                    trailing = {
                        VideoPlayerRowButton(stringResource(MR.strings.subtitle_search_add_language), onAddLanguage)
                    },
                )
            }
        }
        return
    }
    val byLanguage = found.groupBy { it.language }
    state.searchedLanguages.forEach { language ->
        val subtitles = byLanguage[language]?.sortedByDescending { it.downloads } ?: return@forEach
        item(key = "$LANGUAGE_HEADER_ITEM${language.value}") {
            RowGroupHeader(labels.languageNames.getValue(language))
        }
        rowGroupItems(subtitles, key = { "$RESULT_ITEM${it.addedKey}" }) { subtitle ->
            ResultRow(
                subtitle = subtitle,
                pick = state.picks[subtitle.addedKey],
                playing = subtitle.addedKey == actions.playingKey,
                enabled = subtitle.service in usable || state.addedFor(subtitle) != null,
                labels = labels,
                actions = actions,
            )
        }
    }
}

@Composable
private fun ResultRow(
    subtitle: FoundSubtitle,
    pick: VideoPlayerSubtitlePick?,
    playing: Boolean,
    enabled: Boolean,
    labels: OnlineSubtitleLabels,
    actions: VideoPlayerOnlineSubtitlesActions,
) {
    val marks = listOfNotNull(
        (stringResource(MR.strings.subtitle_search_trusted) to BadgeTone.Tertiary).takeIf { subtitle.trusted },
        (stringResource(MR.strings.subtitle_search_ai_translated) to BadgeTone.Secondary).takeIf {
            subtitle.aiTranslated
        },
        (stringResource(MR.strings.subtitle_search_machine_translated) to BadgeTone.Secondary).takeIf {
            subtitle.machineTranslated
        },
        (stringResource(MR.strings.subtitle_search_hearing_impaired) to BadgeTone.Muted).takeIf {
            subtitle.hearingImpaired
        },
        (stringResource(MR.strings.subtitle_search_foreign_parts_only) to BadgeTone.Muted).takeIf {
            subtitle.foreignPartsOnly
        },
    )
    SettingsRow(
        title = subtitle.release,
        subtitle = when (pick) {
            VideoPlayerSubtitlePick.Downloading -> stringResource(MR.strings.subtitle_search_downloading)
            is VideoPlayerSubtitlePick.Failed -> if (pick.reached) {
                stringResource(MR.strings.subtitle_search_download_failed)
            } else {
                stringResource(MR.strings.subtitle_search_download_unreachable)
            }
            null -> labels.downloadCount(subtitle.downloads)
        },
        titleSuffix = if (playing) {
            { StatusPill(stringResource(MR.strings.subtitle_search_playing), StatusTone.Ready) }
        } else {
            null
        },
        below = if (marks.isEmpty()) {
            null
        } else {
            { BadgeGroup { marks.forEach { (text, tone) -> Badge(text = text, tone = tone) } } }
        },
        trailing = when {
            pick == VideoPlayerSubtitlePick.Downloading -> {
                { CircularProgressIndicator(size = ProgressSize.Inline) }
            }
            pick is VideoPlayerSubtitlePick.Failed -> {
                { VideoPlayerRowButton(stringResource(MR.strings.action_retry)) { actions.onPick(subtitle) } }
            }
            playing -> {
                {
                    VideoPlayerRowButton(
                        stringResource(MR.strings.subtitle_search_adjust_timing),
                        actions.onAdjustTiming,
                    )
                }
            }
            else -> null
        },
        enabled = enabled,
        onClick = { actions.onPick(subtitle) }.takeIf { !playing && pick == null },
    )
}

@Composable
private fun downloadCount(count: Int): String {
    val format = remember { NumberFormat.getIntegerInstance() }
    return pluralStringResource(MR.plurals.subtitle_search_download_count, count, format.format(count))
}

private fun timeOfDay(instant: Instant): String =
    DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).format(instant.toJavaInstant().atZone(ZoneId.systemDefault()))

private const val MATCH_ITEM = "match"
private const val QUOTA_ITEM = "quota:"
private const val NOTICE_ITEM = "notice:"
private const val ADDED_HEADER_ITEM = "added"
private const val ADDED_ITEM = "added:"
private const val LANGUAGES_ITEM = "languages"
private const val STATUS_ITEM = "status"
private const val FAILED_ITEM = "failed:"
private const val LANGUAGE_HEADER_ITEM = "language:"
private const val RESULT_ITEM = "result:"
private const val CREDIT_ITEM = "credit:"

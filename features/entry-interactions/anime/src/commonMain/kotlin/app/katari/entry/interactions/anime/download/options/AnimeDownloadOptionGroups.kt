package app.katari.entry.interactions.anime.download.options

import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.anime.download.quality.DownloadQuality
import app.katari.entry.interactions.anime.stream.OFF_SUBTITLE_KEY
import app.katari.entry.interactions.anime.stream.automaticSubtitle
import app.katari.entry.interactions.anime.stream.pickByHeight
import app.katari.entry.interactions.anime.stream.savedSubtitle
import app.katari.entry.interactions.anime.stream.subtitlePreferenceKey
import app.katari.entry.interactions.download.EntryDownloadOption
import app.katari.entry.interactions.download.EntryDownloadOptionGroup
import app.katari.video.engine.spi.tracks.audioChoiceKey
import eu.kanade.tachiyomi.source.entry.VideoAudioTrack
import eu.kanade.tachiyomi.source.entry.VideoPlaybackOption
import eu.kanade.tachiyomi.source.entry.VideoSubtitle
import tachiyomi.domain.entry.model.PreferredHeight
import tachiyomi.domain.entry.model.downloadSetting
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.stringResource

/*
 * The groups of the download window for an episode. Each is keyed by what its pick is saved as.
 */

internal const val OPTION_QUALITY = "quality"
internal const val OPTION_DUB = "dub"
internal const val OPTION_SERVER = "server"
internal const val OPTION_SUBTITLE = "subtitle"
internal const val OPTION_AUDIO = "audio"

/** The one of [qualities] nearest [picked] is selected, so an episode without that height shows what it would get. */
internal fun qualityOptions(
    context: PlatformContext,
    qualities: List<DownloadQuality>,
    picked: PreferredHeight,
): EntryDownloadOptionGroup {
    val listsHeights = qualities.all { it.height is PreferredHeight.Near }
    val selected = qualities.firstOrNull { it.height == picked }
        ?: pickByHeight(qualities, picked) { (it.height as? PreferredHeight.Near)?.height }
        ?: qualities.first()
    return EntryDownloadOptionGroup(
        key = OPTION_QUALITY,
        label = context.stringResource(MR.strings.anime_download_quality),
        options = qualities.map { quality ->
            EntryDownloadOption(
                key = quality.height.downloadSetting,
                label = when (val height = quality.height) {
                    PreferredHeight.Highest -> context.stringResource(MR.strings.anime_quality_highest)
                    PreferredHeight.Lowest -> context.stringResource(MR.strings.anime_quality_smallest)
                    is PreferredHeight.Near -> "${height.height}p".let {
                        if (listsHeights) it else context.stringResource(MR.strings.about_amount_start, it)
                    }
                },
                sizeBytes = quality.sizeBytes,
            )
        },
        selectedKey = selected.height.downloadSetting,
        required = true,
    )
}

internal fun dubOptions(
    context: PlatformContext,
    dubs: List<VideoPlaybackOption>,
    pickedKey: String?,
    watchedKey: String?,
) = EntryDownloadOptionGroup(
    key = OPTION_DUB,
    label = context.stringResource(MR.strings.anime_playback_dub),
    options = dubs.map { dub ->
        EntryDownloadOption(
            key = dub.key,
            label = dub.label,
            note = context.stringResource(MR.strings.anime_download_dub_watched).takeIf { dub.key == watchedKey },
        )
    },
    selectedKey = pickedKey?.takeIf { key -> dubs.any { it.key == key } },
    defaultLabel = context.stringResource(MR.strings.anime_download_automatic).takeIf { dubs.isEmpty() },
    required = dubs.isNotEmpty(),
    missingLabel = context.stringResource(MR.strings.anime_download_dub_missing),
    // Servers are listed per dub.
    reloadsOptions = true,
)

internal fun serverOptions(
    context: PlatformContext,
    servers: List<VideoPlaybackOption>,
    pickedKey: String?,
): EntryDownloadOptionGroup? {
    if (servers.size <= 1) return null
    return EntryDownloadOptionGroup(
        key = OPTION_SERVER,
        label = context.stringResource(MR.strings.server),
        options = servers.map { EntryDownloadOption(it.key, it.label) },
        selectedKey = pickedKey,
        defaultLabel = context.stringResource(MR.strings.anime_download_automatic),
        // Each server has its own streams, and a stream its own qualities, subtitles and audio.
        reloadsOptions = true,
    )
}

internal fun subtitleOptions(
    context: PlatformContext,
    subtitles: List<VideoSubtitle>,
    pickedKey: String?,
    watchedKey: String?,
) = EntryDownloadOptionGroup(
    key = OPTION_SUBTITLE,
    label = context.stringResource(MR.strings.pref_anime_subtitles),
    options = listOf(EntryDownloadOption(OFF_SUBTITLE_KEY, context.stringResource(MR.strings.none))) +
        subtitles
            .map { EntryDownloadOption(subtitlePreferenceKey(it), labelWithLanguage(context, it.label, it.language)) }
            .distinctBy(EntryDownloadOption::key),
    // Older releases saved the subtitle's choice key; the sheet shows it as the row it names.
    selectedKey = pickedKey?.let { key -> savedSubtitle(key, subtitles)?.let(::subtitlePreferenceKey) ?: key },
    automaticKey = automaticSubtitle(watchedKey, subtitles)?.let(::subtitlePreferenceKey) ?: OFF_SUBTITLE_KEY,
)

internal fun audioOptions(
    context: PlatformContext,
    tracks: List<VideoAudioTrack>,
    pickedKey: String?,
): EntryDownloadOptionGroup? {
    val options = tracks
        .map { EntryDownloadOption(audioChoiceKey(it), labelWithLanguage(context, it.label, it.language)) }
        .distinctBy(EntryDownloadOption::key)
    if (options.size <= 1) return null
    return EntryDownloadOptionGroup(
        key = OPTION_AUDIO,
        label = context.stringResource(MR.strings.anime_playback_audio),
        options = options,
        selectedKey = pickedKey,
        defaultLabel = context.stringResource(MR.strings.anime_download_automatic),
    )
}

private fun labelWithLanguage(context: PlatformContext, label: String, language: String?): String =
    language?.takeIf(String::isNotBlank)?.let { context.stringResource(MR.strings.name_with_note, label, it) } ?: label

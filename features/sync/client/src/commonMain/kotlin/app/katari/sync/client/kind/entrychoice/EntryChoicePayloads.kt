package app.katari.sync.client.kind.entrychoice

import app.katari.sync.records.payload.Stamped
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber

/** Whether library updates check the entry regardless of its category's rules: `always` or `never`. */
@Serializable
data class EntryUpdateModePayload(
    @ProtoNumber(1) val entryKey: String,
    @ProtoNumber(2) val mode: Stamped<String>,
)

/**
 * What the entry chose for its new chapters, for one action: `download` or a kind of chapter work's id, done for it
 * `always` or `never`.
 */
@Serializable
data class EntryNewChapterModePayload(
    @ProtoNumber(1) val entryKey: String,
    @ProtoNumber(2) val action: String,
    @ProtoNumber(3) val mode: Stamped<String>,
)

/** A scanlator whose chapters the entry hides. */
@Serializable
data class ExcludedScanlatorPayload(
    @ProtoNumber(1) val entryKey: String,
    @ProtoNumber(2) val scanlator: String,
    @ProtoNumber(3) val removed: Stamped<Boolean>,
)

/** Whether the person chose to hide or to see the entry's chapters in [language], a tag. */
@Serializable
data class EntryLanguageChoicePayload(
    @ProtoNumber(1) val entryKey: String,
    @ProtoNumber(2) val language: String,
    @ProtoNumber(3) val hidden: Stamped<Boolean>,
)

/** One reader or player setting the entry overrides, encoded by the viewer that owns it. */
@Serializable
data class ViewerSettingPayload(
    @ProtoNumber(1) val entryKey: String,
    @ProtoNumber(2) val providerId: String,
    @ProtoNumber(3) val settingKey: String,
    @ProtoNumber(4) val encodedValue: Stamped<String>,
)

@Serializable
data class DownloadPreferencesPayload(
    @ProtoNumber(1) val entryKey: String,
    @ProtoNumber(2) val dubKey: Stamped<String?>,
    @ProtoNumber(3) val streamKey: Stamped<String?>,
    @ProtoNumber(4) val subtitleKey: Stamped<String?>,
    @ProtoNumber(5) val qualityMode: Stamped<String>,
    @ProtoNumber(6) val serverKey: Stamped<String?>,
    @ProtoNumber(7) val audioKey: Stamped<String?>,
)

@Serializable
data class TranslationLanguagesPayload(
    @ProtoNumber(1) val entryKey: String,
    @ProtoNumber(2) val contentLanguage: Stamped<String?>,
    @ProtoNumber(3) val targetLanguage: Stamped<String?>,
)

/** The AniList or MyAnimeList series the person picked for a season group's intro and outro times. */
@Serializable
data class IntroTimesPickPayload(
    @ProtoNumber(1) val entryKey: String,
    /** The season group, empty for the whole entry. */
    @ProtoNumber(2) val groupKey: String,
    @ProtoNumber(3) val match: Stamped<IntroTimesMatch>,
)

@Serializable
data class IntroTimesMatch(
    @ProtoNumber(1) val anilistId: Long? = null,
    @ProtoNumber(2) val malId: Long? = null,
    @ProtoNumber(3) val title: String? = null,
    @ProtoNumber(4) val year: Long? = null,
    @ProtoNumber(5) val firstEpisode: Long? = null,
    @ProtoNumber(6) val episodes: Long? = null,
)

/** The series or film the person picked as a season group's match by ids. */
@Serializable
data class MediaMatchPickPayload(
    @ProtoNumber(1) val entryKey: String,
    /** The season group, empty for the whole entry. */
    @ProtoNumber(2) val groupKey: String,
    @ProtoNumber(3) val match: Stamped<MediaMatchPick>,
)

/** Without [title] it is None; [season] and [firstEpisode] are null for a film. */
@Serializable
data class MediaMatchPick(
    @ProtoNumber(1) val tvdbId: Long? = null,
    @ProtoNumber(2) val tmdbId: Long? = null,
    @ProtoNumber(3) val imdbId: String? = null,
    @ProtoNumber(4) val title: String? = null,
    @ProtoNumber(5) val year: Long? = null,
    @ProtoNumber(6) val season: Long? = null,
    @ProtoNumber(7) val firstEpisode: Long? = null,
)

/** What the player picks for the entry. Picture framing, zoom and pan stay with each screen. */
@Serializable
data class PlaybackPreferencesPayload(
    @ProtoNumber(1) val entryKey: String,
    @ProtoNumber(2) val dubKey: Stamped<String?>,
    @ProtoNumber(3) val streamKey: Stamped<String?>,
    @ProtoNumber(4) val sourceQualityKey: Stamped<String?>,
    @ProtoNumber(5) val subtitleKey: Stamped<String?>,
    @ProtoNumber(15) val playerEngine: Stamped<String?>,
    @ProtoNumber(16) val serverKey: Stamped<String?>,
)

/** The entry's own subtitle look, every field null while it follows the default look. */
@Serializable
data class SubtitleLookPayload(
    @ProtoNumber(1) val entryKey: String,
    @ProtoNumber(2) val offsetX: Stamped<Double?>,
    @ProtoNumber(3) val offsetY: Stamped<Double?>,
    @ProtoNumber(4) val textSize: Stamped<Double?>,
    /** ARGB. */
    @ProtoNumber(5) val textColor: Stamped<Long?>,
    @ProtoNumber(6) val backgroundColor: Stamped<Long?>,
    @ProtoNumber(7) val backgroundOpacity: Stamped<Double?>,
    @ProtoNumber(8) val textEdge: Stamped<String?>,
    @ProtoNumber(9) val position: Stamped<String?>,
)

/** The quality the player holds the entry's videos to. */
@Serializable
data class PlayerQualityPayload(
    @ProtoNumber(1) val entryKey: String,
    @ProtoNumber(2) val quality: Stamped<PlayerQuality>,
)

@Serializable
data class PlayerQuality(
    /** `playback_preferences.player_quality_mode`. */
    @ProtoNumber(1) val mode: String,
    @ProtoNumber(2) val height: Long? = null,
)

/** How the entry's chapter list is filtered, sorted and shown. */
@Serializable
data class ChapterViewPayload(
    @ProtoNumber(1) val entryKey: String,
    /** `entries.chapter_flags`. */
    @ProtoNumber(2) val flags: Stamped<Long>,
)

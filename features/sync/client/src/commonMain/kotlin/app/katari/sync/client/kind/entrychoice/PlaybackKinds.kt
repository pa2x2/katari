package app.katari.sync.client.kind.entrychoice

import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.katari.sync.client.apply.ApplyOutcome
import app.katari.sync.client.apply.LocalWrites
import app.katari.sync.client.apply.idOr
import app.katari.sync.client.capture.CaptureTrigger.Field
import app.katari.sync.client.merge.latest
import app.katari.sync.client.part.DataGroup
import app.katari.sync.client.part.ViewerSettingPreferences
import app.katari.sync.client.record.LocalRead
import app.katari.sync.client.record.LocalReads
import app.katari.sync.client.record.LocalRef
import app.katari.sync.client.record.SyncedKind
import app.katari.sync.client.setting.scope.MenuSettings
import app.katari.sync.client.setting.scope.PreferenceScopes

/**
 * What the player picks for an entry. Its table's row also holds the entry's subtitle look ([SubtitleLookKind]) and
 * quality ([PlayerQualityKind]), records of their own, as each stands in for an app setting and syncs only with it.
 * Version 1 held them too; those fields of its records stay unread.
 *
 * Local ref: `[entry_id]`.
 */
object PlaybackPreferencesKind : SyncedKind<PlaybackPreferencesPayload>(
    "entry.playback-preferences",
    2,
    PlaybackPreferencesPayload.serializer(),
    Absence.TOMBSTONE,
    oldestReadableVersion = 1,
) {
    override val dataGroup = DataGroup.TITLE_CHOICES

    override val capture = triggers(
        "playback_preferences",
        listOf("entry_id"),
        listOf(
            Field(2, "dub_key"),
            Field(3, "stream_key"),
            Field(4, "source_quality_key"),
            Field(5, "subtitle_key"),
            Field(15, "player_engine"),
            Field(16, "server_key"),
        ),
    )

    override suspend fun read(reads: LocalReads, ref: LocalRef): LocalRead<PlaybackPreferencesPayload> {
        val row = reads.database.sync_local_rowsQueries.playbackPreferencesRow(ref.long(0)).awaitAsOneOrNull()
        return entryChoice(reads, ref.long(0), row) { entryKey, row, previous, stamps ->
            PlaybackPreferencesPayload(
                entryKey = entryKey,
                dubKey = stamps.field(2, row.dub_key, previous?.dubKey),
                streamKey = stamps.field(3, row.stream_key, previous?.streamKey),
                sourceQualityKey = stamps.field(4, row.source_quality_key, previous?.sourceQualityKey),
                subtitleKey = stamps.field(5, row.subtitle_key, previous?.subtitleKey),
                playerEngine = stamps.field(15, row.player_engine, previous?.playerEngine),
                serverKey = stamps.field(16, row.server_key, previous?.serverKey),
            )
        }
    }

    override fun merge(local: PlaybackPreferencesPayload, incoming: PlaybackPreferencesPayload) = local.copy(
        dubKey = latest(local.dubKey, incoming.dubKey),
        streamKey = latest(local.streamKey, incoming.streamKey),
        sourceQualityKey = latest(local.sourceQualityKey, incoming.sourceQualityKey),
        subtitleKey = latest(local.subtitleKey, incoming.subtitleKey),
        playerEngine = latest(local.playerEngine, incoming.playerEngine),
        serverKey = latest(local.serverKey, incoming.serverKey),
    )

    override suspend fun apply(writes: LocalWrites, key: String, payload: PlaybackPreferencesPayload): ApplyOutcome {
        val entryId = writes.entryId(payload.entryKey).idOr { return it }
        writes.database.sync_applyQueries.upsertPlaybackPreferences(
            entryId = entryId,
            dubKey = payload.dubKey.value,
            streamKey = payload.streamKey.value,
            sourceQualityKey = payload.sourceQualityKey.value,
            subtitleKey = payload.subtitleKey.value,
            playerEngine = payload.playerEngine.value,
            serverKey = payload.serverKey.value,
        )
        return ApplyOutcome.Applied(LocalRef.of(entryId))
    }

    override suspend fun applyDeletion(writes: LocalWrites, key: String, ref: LocalRef?): ApplyOutcome {
        ref?.let { writes.database.sync_applyQueries.clearPlaybackPreferences(it.long(0)) }
        return ApplyOutcome.Applied(null)
    }

    override fun entryKeyOf(payload: PlaybackPreferencesPayload) = payload.entryKey
}

/**
 * An entry's own subtitle look, which stands in for the default subtitle look and syncs only while that does. An entry
 * that never had one makes no record.
 *
 * Local ref: `[entry_id]`.
 */
object SubtitleLookKind : SyncedKind<SubtitleLookPayload>(
    "entry.subtitle-look",
    1,
    SubtitleLookPayload.serializer(),
    Absence.TOMBSTONE,
) {
    override val dataGroup = DataGroup.TITLE_CHOICES

    override val capture = triggers(
        "playback_preferences",
        listOf("entry_id"),
        listOf(
            Field(2, "subtitle_offset_x"),
            Field(3, "subtitle_offset_y"),
            Field(4, "subtitle_text_size"),
            Field(5, "subtitle_text_color"),
            Field(6, "subtitle_background_color"),
            Field(7, "subtitle_background_opacity"),
            Field(8, "subtitle_text_edge"),
            Field(9, "subtitle_position"),
        ),
    )

    override suspend fun read(reads: LocalReads, ref: LocalRef): LocalRead<SubtitleLookPayload> {
        val row = reads.database.sync_local_rowsQueries.subtitleLookRow(ref.long(0)).awaitAsOneOrNull()
            ?.takeIf { it.is_own || isRecorded(reads, ref) }
        return entryChoice(reads, ref.long(0), row) { entryKey, row, previous, stamps ->
            SubtitleLookPayload(
                entryKey = entryKey,
                offsetX = stamps.field(2, row.subtitle_offset_x, previous?.offsetX),
                offsetY = stamps.field(3, row.subtitle_offset_y, previous?.offsetY),
                textSize = stamps.field(4, row.subtitle_text_size, previous?.textSize),
                textColor = stamps.field(5, row.subtitle_text_color, previous?.textColor),
                backgroundColor = stamps.field(6, row.subtitle_background_color, previous?.backgroundColor),
                backgroundOpacity = stamps.field(7, row.subtitle_background_opacity, previous?.backgroundOpacity),
                textEdge = stamps.field(8, row.subtitle_text_edge, previous?.textEdge),
                position = stamps.field(9, row.subtitle_position, previous?.position),
            )
        }
    }

    // The default look's settings sync or stay as one, so any of them says whether they do
    override fun overriddenSetting(payload: SubtitleLookPayload, viewerSettings: ViewerSettingPreferences) =
        PreferenceScopes.keysOf(MenuSettings.DEFAULT_SUBTITLE_LOOK).first()

    override fun merge(local: SubtitleLookPayload, incoming: SubtitleLookPayload) = local.copy(
        offsetX = latest(local.offsetX, incoming.offsetX),
        offsetY = latest(local.offsetY, incoming.offsetY),
        textSize = latest(local.textSize, incoming.textSize),
        textColor = latest(local.textColor, incoming.textColor),
        backgroundColor = latest(local.backgroundColor, incoming.backgroundColor),
        backgroundOpacity = latest(local.backgroundOpacity, incoming.backgroundOpacity),
        textEdge = latest(local.textEdge, incoming.textEdge),
        position = latest(local.position, incoming.position),
    )

    override suspend fun apply(writes: LocalWrites, key: String, payload: SubtitleLookPayload): ApplyOutcome {
        val entryId = writes.entryId(payload.entryKey).idOr { return it }
        writes.database.sync_applyQueries.upsertSubtitleLook(
            entryId = entryId,
            offsetX = payload.offsetX.value,
            offsetY = payload.offsetY.value,
            textSize = payload.textSize.value,
            textColor = payload.textColor.value,
            backgroundColor = payload.backgroundColor.value,
            backgroundOpacity = payload.backgroundOpacity.value,
            textEdge = payload.textEdge.value,
            position = payload.position.value,
        )
        return ApplyOutcome.Applied(LocalRef.of(entryId))
    }

    override suspend fun applyDeletion(writes: LocalWrites, key: String, ref: LocalRef?): ApplyOutcome {
        ref?.let { writes.database.sync_applyQueries.clearSubtitleLook(it.long(0)) }
        return ApplyOutcome.Applied(null)
    }

    override fun entryKeyOf(payload: SubtitleLookPayload) = payload.entryKey
}

/**
 * The quality picked in the player for an entry, which stands in for the preferred quality and syncs only while that
 * does. An entry that never had one makes no record.
 *
 * Local ref: `[entry_id]`.
 */
object PlayerQualityKind : SyncedKind<PlayerQualityPayload>(
    "entry.player-quality",
    1,
    PlayerQualityPayload.serializer(),
    Absence.TOMBSTONE,
) {
    private const val PREFERRED_QUALITY = "anime_preferred_quality_height"
    private const val AUTO = "auto"

    override val dataGroup = DataGroup.TITLE_CHOICES

    override val capture = triggers(
        "playback_preferences",
        listOf("entry_id"),
        listOf(Field(2, "player_quality_mode", "player_quality_height")),
    )

    override suspend fun read(reads: LocalReads, ref: LocalRef): LocalRead<PlayerQualityPayload> {
        val row = reads.database.sync_local_rowsQueries.playerQualityRow(ref.long(0)).awaitAsOneOrNull()
            ?.takeIf { it.player_quality_mode != AUTO || isRecorded(reads, ref) }
        return entryChoice(reads, ref.long(0), row) { entryKey, row, previous, stamps ->
            val quality = PlayerQuality(row.player_quality_mode, row.player_quality_height)
            PlayerQualityPayload(entryKey, stamps.field(2, quality, previous?.quality))
        }
    }

    override fun overriddenSetting(payload: PlayerQualityPayload, viewerSettings: ViewerSettingPreferences) =
        PREFERRED_QUALITY

    override fun merge(local: PlayerQualityPayload, incoming: PlayerQualityPayload) = local.copy(
        quality = latest(local.quality, incoming.quality),
    )

    override suspend fun apply(writes: LocalWrites, key: String, payload: PlayerQualityPayload): ApplyOutcome {
        val entryId = writes.entryId(payload.entryKey).idOr { return it }
        val quality = payload.quality.value
        writes.database.sync_applyQueries.upsertPlayerQuality(entryId, quality.mode, quality.height)
        return ApplyOutcome.Applied(LocalRef.of(entryId))
    }

    override suspend fun applyDeletion(writes: LocalWrites, key: String, ref: LocalRef?): ApplyOutcome {
        ref?.let { writes.database.sync_applyQueries.clearPlayerQuality(it.long(0)) }
        return ApplyOutcome.Applied(null)
    }

    override fun entryKeyOf(payload: PlayerQualityPayload) = payload.entryKey
}

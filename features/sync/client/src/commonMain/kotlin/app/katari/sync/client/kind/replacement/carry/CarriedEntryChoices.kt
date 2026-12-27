package app.katari.sync.client.kind.replacement.carry

import app.katari.sync.client.kind.entrychoice.ChapterViewKind
import app.katari.sync.client.kind.entrychoice.ChapterViewPayload
import app.katari.sync.client.kind.entrychoice.DownloadPreferencesKind
import app.katari.sync.client.kind.entrychoice.DownloadPreferencesPayload
import app.katari.sync.client.kind.entrychoice.EntryLanguageChoiceKind
import app.katari.sync.client.kind.entrychoice.EntryLanguageChoicePayload
import app.katari.sync.client.kind.entrychoice.EntryNewChapterModeKind
import app.katari.sync.client.kind.entrychoice.EntryNewChapterModePayload
import app.katari.sync.client.kind.entrychoice.EntryUpdateModeKind
import app.katari.sync.client.kind.entrychoice.EntryUpdateModePayload
import app.katari.sync.client.kind.entrychoice.ExcludedScanlatorKind
import app.katari.sync.client.kind.entrychoice.ExcludedScanlatorPayload
import app.katari.sync.client.kind.entrychoice.IntroTimesPickKind
import app.katari.sync.client.kind.entrychoice.IntroTimesPickPayload
import app.katari.sync.client.kind.entrychoice.MediaMatchPickKind
import app.katari.sync.client.kind.entrychoice.MediaMatchPickPayload
import app.katari.sync.client.kind.entrychoice.PlaybackPreferencesKind
import app.katari.sync.client.kind.entrychoice.PlaybackPreferencesPayload
import app.katari.sync.client.kind.entrychoice.PlayerQualityKind
import app.katari.sync.client.kind.entrychoice.PlayerQualityPayload
import app.katari.sync.client.kind.entrychoice.SubtitleLookKind
import app.katari.sync.client.kind.entrychoice.SubtitleLookPayload
import app.katari.sync.client.kind.entrychoice.TranslationLanguagesKind
import app.katari.sync.client.kind.entrychoice.TranslationLanguagesPayload
import app.katari.sync.client.kind.entrychoice.ViewerSettingKind
import app.katari.sync.client.kind.entrychoice.ViewerSettingPayload
import app.katari.sync.client.record.SyncedKind
import app.katari.sync.records.RecordKeys
import app.katari.sync.records.payload.Stamped
import tachiyomi.domain.entry.migration.MigrationNewChapterModes
import tachiyomi.domain.entry.migration.MigrationTranslationChoices

/**
 * The person's choices about an entry, carried over a replacement to the entry that replaced it. A migration carries
 * the ones local migration does: viewer settings, playback preferences with the subtitle look and quality, the
 * chapter list's display and filters, the translation choices [MigrationTranslationChoices] names and the new-chapter
 * choices [MigrationNewChapterModes] names. The update mode, excluded scanlators, chosen languages, download
 * preferences and intro picks stay with the old entry, as they do when migrating here; a move, being the same entry,
 * takes them all.
 */
internal class CarriedEntryChoices(private val carry: ReplacementCarry) {

    suspend fun choice(from: Any) {
        when (from) {
            is ViewerSettingPayload -> carried(ViewerSettingKind, from.providerId, from.settingKey) { to ->
                from.copy(entryKey = carry.to, encodedValue = pick(from.encodedValue, to?.encodedValue))
            }
            is PlaybackPreferencesPayload -> carried(PlaybackPreferencesKind) { to -> playbackPreferences(from, to) }
            is SubtitleLookPayload -> carried(SubtitleLookKind) { to -> subtitleLook(from, to) }
            is PlayerQualityPayload -> carried(PlayerQualityKind) { to ->
                from.copy(entryKey = carry.to, quality = pick(from.quality, to?.quality))
            }
            // An entry that joined one in the library already leaves that one's list as it is
            is ChapterViewPayload -> if (carry.isMove || !carry.joins) {
                carried(ChapterViewKind) { to ->
                    from.copy(entryKey = carry.to, flags = pick(from.flags, to?.flags))
                }
            }
            is TranslationLanguagesPayload -> translationLanguages(from)
            is EntryNewChapterModePayload -> carried(EntryNewChapterModeKind, from.action) { to ->
                if (carry.isMove || to == null) {
                    from.copy(entryKey = carry.to, mode = pick(from.mode, to?.mode))
                } else {
                    null
                }
            }
            is EntryUpdateModePayload -> if (carry.isMove) {
                carried(EntryUpdateModeKind) { to -> from.copy(entryKey = carry.to, mode = pick(from.mode, to?.mode)) }
            }
            is ExcludedScanlatorPayload -> if (carry.isMove) {
                carried(ExcludedScanlatorKind, from.scanlator) { to ->
                    from.copy(entryKey = carry.to, removed = pick(from.removed, to?.removed))
                }
            }
            is EntryLanguageChoicePayload -> if (carry.isMove) {
                carried(EntryLanguageChoiceKind, from.language) { to ->
                    from.copy(entryKey = carry.to, hidden = pick(from.hidden, to?.hidden))
                }
            }
            is DownloadPreferencesPayload -> if (carry.isMove) {
                carried(DownloadPreferencesKind) { to -> downloadPreferences(from, to) }
            }
            is IntroTimesPickPayload -> if (carry.isMove) {
                carried(IntroTimesPickKind, from.groupKey) { to ->
                    from.copy(entryKey = carry.to, match = pick(from.match, to?.match))
                }
            }
            is MediaMatchPickPayload -> if (carry.isMove) {
                carried(MediaMatchPickKind, from.groupKey) { to ->
                    from.copy(entryKey = carry.to, match = pick(from.match, to?.match))
                }
            }
        }
    }

    /** A migration sets the new entry's choices as [MigrationTranslationChoices.appliedTo] does; a move takes them. */
    private suspend fun translationLanguages(from: TranslationLanguagesPayload) {
        carried(TranslationLanguagesKind) { to ->
            if (carry.isMove) {
                return@carried from.copy(
                    entryKey = carry.to,
                    contentLanguage = pick(from.contentLanguage, to?.contentLanguage),
                    targetLanguage = pick(from.targetLanguage, to?.targetLanguage),
                )
            }
            val targetLanguage: Stamped<String?> = to?.targetLanguage ?: Stamped(null, Stamped.UNKNOWN_EDIT)
            val migrated = MigrationTranslationChoices(from.targetLanguage.value)
                .appliedTo(MigrationTranslationChoices(targetLanguage.value))
            TranslationLanguagesPayload(
                entryKey = carry.to,
                contentLanguage = to?.contentLanguage ?: Stamped(null, Stamped.UNKNOWN_EDIT),
                targetLanguage = ruled(migrated.targetLanguage, from.targetLanguage, targetLanguage),
            )
        }
    }

    private fun Picks.playbackPreferences(
        from: PlaybackPreferencesPayload,
        to: PlaybackPreferencesPayload?,
    ) = from.copy(
        entryKey = carry.to,
        dubKey = pick(from.dubKey, to?.dubKey),
        streamKey = pick(from.streamKey, to?.streamKey),
        sourceQualityKey = pick(from.sourceQualityKey, to?.sourceQualityKey),
        subtitleKey = pick(from.subtitleKey, to?.subtitleKey),
        playerEngine = pick(from.playerEngine, to?.playerEngine),
        serverKey = pick(from.serverKey, to?.serverKey),
    )

    private fun Picks.subtitleLook(from: SubtitleLookPayload, to: SubtitleLookPayload?) = from.copy(
        entryKey = carry.to,
        offsetX = pick(from.offsetX, to?.offsetX),
        offsetY = pick(from.offsetY, to?.offsetY),
        textSize = pick(from.textSize, to?.textSize),
        textColor = pick(from.textColor, to?.textColor),
        backgroundColor = pick(from.backgroundColor, to?.backgroundColor),
        backgroundOpacity = pick(from.backgroundOpacity, to?.backgroundOpacity),
        textEdge = pick(from.textEdge, to?.textEdge),
        position = pick(from.position, to?.position),
    )

    private fun Picks.downloadPreferences(
        from: DownloadPreferencesPayload,
        to: DownloadPreferencesPayload?,
    ) = from.copy(
        entryKey = carry.to,
        dubKey = pick(from.dubKey, to?.dubKey),
        streamKey = pick(from.streamKey, to?.streamKey),
        subtitleKey = pick(from.subtitleKey, to?.subtitleKey),
        qualityMode = pick(from.qualityMode, to?.qualityMode),
        serverKey = pick(from.serverKey, to?.serverKey),
        audioKey = pick(from.audioKey, to?.audioKey),
    )

    /**
     * Writes what [build] makes of the new entry's record of [kind], keyed by [keyParts], when it carries an edit made
     * after the replacement and changes the record. [build] returns null to leave it.
     */
    private suspend fun <P : Any> carried(kind: SyncedKind<P>, vararg keyParts: String, build: Picks.(to: P?) -> P?) {
        val key = RecordKeys.derive(kind.name, carry.to, *keyParts)
        val to = carry.stored(kind, key)
        val picks = Picks()
        val carried = picks.build(to) ?: return
        if (picks.edited && carried != to) carry.writes.change(kind, key, carried)
    }

    /**
     * [ReplacementCarry.pick] and [ReplacementCarry.ruled], noting whether any field took an edit made after the
     * replacement: a record without one has nothing to carry, whatever the new entry holds.
     */
    private inner class Picks {
        var edited = false
            private set

        fun <T> pick(source: Stamped<T>, target: Stamped<T>?): Stamped<T> {
            if (carry.after(source) != null) edited = true
            return carry.pick(source, target)
        }

        fun <T> ruled(value: T, source: Stamped<*>, target: Stamped<T>): Stamped<T> =
            carry.ruled(value, source, target).also { if (it !== target) edited = true }
    }
}

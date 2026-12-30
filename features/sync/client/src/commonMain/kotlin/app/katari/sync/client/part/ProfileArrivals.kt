package app.katari.sync.client.part

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.katari.sync.client.apply.SyncWriting
import app.katari.sync.client.kind.entry.EntryKind
import app.katari.sync.client.kind.localtitle.LOCAL_SOURCE_REFERENCE
import app.katari.sync.client.kind.profile.ProfileKind
import app.katari.sync.client.kind.replacement.movedTo
import app.katari.sync.client.payload.SourceReference
import app.katari.sync.client.preference.SyncPreferences
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import tachiyomi.core.common.preference.minusAssign
import tachiyomi.core.common.preference.plusAssign
import tachiyomi.data.Database
import tachiyomi.data.DatabaseHandler

/**
 * Takes in what the account has of the profiles this device starts syncing. The choice is saved before the records can
 * follow it, so a profile stays noted ([SyncPreferences.profilesArriving]) until they have: cut off in between, as by
 * the app closing, it would otherwise sync from then on with most of it missing here. The next run goes on with it
 * ([finish]).
 */
@Inject
@SingleIn(AppScope::class)
class ProfileArrivals(
    private val handler: DatabaseHandler,
    private val preferences: SyncPreferences,
    private val writing: SyncWriting,
) {
    /** Keeps a run that starts meanwhile from taking the profile in a second time. */
    private val taking = Mutex()

    /**
     * Saves with [save] that this device syncs the profile [uuid], then takes it in. Whether it is here is asked before:
     * a run under way takes in what comes for it as soon as that is saved, which brings back the profile with that alone.
     */
    internal suspend fun bring(uuid: String, save: () -> Unit) = taking.withLock {
        writing.recordEdits()
        val isHere = handler.await { sync_applyQueries.profileId(uuid).awaitAsOneOrNull() } != null
        preferences.profilesArriving += uuid
        save()
        takeIn(uuid, whole = !isHere)
    }

    /**
     * Takes in the profiles still noted, every record of them, as nothing tells how much of one is here. It comes
     * before a run takes in anything new: a single chapter arriving for a profile that isn't here would bring the
     * profile back with that chapter's title alone.
     */
    internal suspend fun finish() = taking.withLock {
        preferences.profilesArriving.get().forEach { takeIn(it, whole = true) }
    }

    private suspend fun takeIn(uuid: String, whole: Boolean) {
        writing.writeHoldingFailures(arriving = false) { it.takeInProfile(uuid, whole) }
        preferences.profilesArriving -= uuid
    }

    /**
     * Notes the synced profiles that lack titles their records still have, once after an update from a version that
     * took a profile off this device as it was switched off, and lost most of it where switching it on was cut off.
     */
    suspend fun noteIncomplete() {
        val choices = preferences.choices()
        preferences.profilesArriving += handler.await { incompleteProfiles() }.filter(choices::syncsProfile)
    }

    private suspend fun Database.incompleteProfiles(): Set<String> {
        val profiles = sync_recordsQueries.byKind(ProfileKind.name).awaitAsList()
            .filterNot { it.deleted }
            .associate { ProfileKind.decode(it.payload).uuid to it.local_ref }
        val missing = profiles.filterValues { it == null }.keys
        val lackingTitles = sync_recordsQueries.liveWithoutRow(EntryKind.name).awaitAsList().mapNotNull { record ->
            val title = EntryKind.decode(record.payload)
            title.profileUuid.takeIf {
                // One outside the Library may have been cleared from the database
                title.favorite.value && it in profiles && it !in missing && lost(record.record_key, title.source)
            }
        }
        return missing + lackingTitles - ProfileKind.DEFAULT_UUID
    }

    /** Whether the title [key] should be here, rather than waiting, moved to another profile or a local one. */
    private suspend fun Database.lost(key: String, source: SourceReference): Boolean =
        source != LOCAL_SOURCE_REFERENCE &&
            sync_pendingQueries.get(key).awaitAsOneOrNull() == null &&
            movedTo(key) == null
}

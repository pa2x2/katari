package app.katari.sync.client.kind.entry

import app.cash.sqldelight.async.coroutines.await
import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.katari.core.common.extensions.EMPTY
import app.katari.sync.client.apply.ApplyOutcome
import app.katari.sync.client.apply.LocalWrites
import app.katari.sync.client.apply.Resolved
import app.katari.sync.client.apply.idOr
import app.katari.sync.client.capture.CaptureTrigger
import app.katari.sync.client.capture.CaptureTrigger.Event
import app.katari.sync.client.capture.CaptureTrigger.Field
import app.katari.sync.client.capture.CaptureTrigger.Owner
import app.katari.sync.client.file.local.FileOwner
import app.katari.sync.client.file.local.want
import app.katari.sync.client.file.local.wanted
import app.katari.sync.client.kind.entrychoice.recordedChapterFlags
import app.katari.sync.client.kind.localtitle.LOCAL_SOURCE_REFERENCE
import app.katari.sync.client.kind.profile.ProfileKind
import app.katari.sync.client.kind.replacement.StandingReplacement
import app.katari.sync.client.kind.replacement.movedTo
import app.katari.sync.client.kind.replacement.replacementOf
import app.katari.sync.client.kind.replacement.standingReplacement
import app.katari.sync.client.merge.fieldOfNewer
import app.katari.sync.client.merge.latest
import app.katari.sync.client.part.ChoiceSet
import app.katari.sync.client.part.DataGroup
import app.katari.sync.client.payload.SourceReference
import app.katari.sync.client.record.FieldStamps
import app.katari.sync.client.record.LocalRead
import app.katari.sync.client.record.LocalReads
import app.katari.sync.client.record.LocalRef
import app.katari.sync.client.record.RecordRef
import app.katari.sync.client.record.SyncedKind
import app.katari.sync.client.record.isLocal
import app.katari.sync.protocol.clock.HybridTimestamp
import app.katari.sync.protocol.file.FileCategory
import app.katari.sync.protocol.file.FileReference
import app.katari.sync.records.localtitle.LocalTitleId
import app.katari.sync.records.payload.Stamped
import eu.kanade.tachiyomi.source.entry.EntryRating
import kotlinx.serialization.json.JsonObject
import tachiyomi.data.UpdateStrategyColumnAdapter
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.source.model.StubSource

/**
 * Entries, keyed by profile uuid, source identity, URL and type ([LocalReads.entryKey]). Local ref: `[entries._id]`.
 *
 * Only the person's fields are captured, so a source refresh rewriting the title or description is no change; the
 * metadata travels with the next change the person makes. A refresh that replaces stand-ins for the source's details
 * (`entries_placeholder_details`) has the record read again at once, as no edit. The custom cover is the file the
 * person set ([FileOwner.CustomCover]), captured from the app's file store rather than by a trigger
 * ([app.katari.sync.client.file.capture.FileCapture]). An entry joins sync when it is added to the library, or
 * when a record of it (a read chapter, history) needs it as a parent. Entries are never deleted as records: rows of
 * entries outside the library are removed as cache, and a move to another profile is an entry replacement record.
 *
 * An entry of the local source is in the library of the devices it was added on only, so its record says nothing of
 * that. It has a row where its files are on the device or the account keeps the title, and its row may be made after
 * its record came: values no edit here touched are the record's until the row takes them in ([LocalWrites.takeIn]).
 */
object EntryKind : SyncedKind<EntryPayload>(LocalReads.ENTRY, 1, EntryPayload.serializer(), Absence.KEEP) {
    override fun profileOf(payload: EntryPayload) = payload.profileUuid

    override val capture = listOf(
        CaptureTrigger("entries", Event.INSERT, listOf("NEW._id"), condition = "NEW.favorite = 1"),
        CaptureTrigger(
            "entries",
            Event.UPDATE,
            listOf("NEW._id"),
            fields = listOf(
                Field(5, "favorite"),
                Field(6, "date_added"),
                Field(7, "display_name"),
                Field(8, "notes"),
                Field(9, "library_pinned"),
                Field(10, "viewer"),
                // A move to another profile gives the entry a new key, and so a new record.
                Field(Field.EVERY, "profile_id"),
            ),
        ),
        // Its details were fetched where it held stand-ins for them, so devices that create it get the source's
        CaptureTrigger(
            "entries_placeholder_details",
            Event.DELETE,
            listOf("OLD.entry_id"),
            owners = listOf(Owner.entry()),
            personsEdit = false,
        ),
    )

    /** `sync_outbox.fields` for a change of the custom cover alone. */
    internal const val CUSTOM_COVER_FIELDS: Long = 1L shl 13

    fun ref(entryId: Long): LocalRef = LocalRef.of(entryId)

    override suspend fun key(reads: LocalReads, ref: LocalRef): String? = reads.entryKey(ref.long(0))

    override suspend fun read(reads: LocalReads, ref: LocalRef): LocalRead<EntryPayload> {
        val row = reads.entry(ref.long(0)) ?: return LocalRead.Missing
        val key = reads.entryKeyOf(row)
        // A cover sync knows nothing of here, as after a restore wrote the row under a new ID, leaves the record's.
        val cover = reads.database.wanted(FileOwner.CustomCover(row._id))
        val replaced = reads.database.standingReplacement(key)
        // A merged entry's listed titles come first, so a device creating it has them to put inside it
        val listedIds = if (row.merged_by_source) reads.sourceListing(row.profile_id, row._id) else emptyList()
        val listedKeys = listedIds.mapNotNull { id -> reads.entryKey(id)?.let { id to it } }
        return LocalRead.Found(
            key = key,
            parents = listOf(RecordRef(ProfileKind, ProfileKind.ref(row.profile_uuid))) +
                listedKeys.map { (id, _) -> RecordRef(EntryKind, ref(id)) },
        ) { previous, stamps ->
            fun <T> field(number: Int, value: T, held: Stamped<T>?): Stamped<T> =
                if (row.isLocal) stamps.editedField(number, value, held) else stamps.field(number, value, held)

            EntryPayload(
                profileUuid = row.profile_uuid,
                source = SourceReference(row.id_scheme, row.external_id),
                url = row.url,
                type = row.type,
                favorite = if (row.isLocal) NOT_IN_LIBRARY else stamps.field(5, row.favorite, previous?.favorite),
                dateAdded = if (row.isLocal) NEVER_ADDED else stamps.field(6, row.date_added, previous?.dateAdded),
                displayName = field(7, row.display_name, previous?.displayName),
                notes = field(8, row.notes, previous?.notes),
                // Outside the library the row holds no pin, which this device's removal didn't take away elsewhere
                libraryPinned = previous?.libraryPinned?.takeIf { row.isLocal && !row.favorite }
                    ?: field(9, row.library_pinned, previous?.libraryPinned),
                viewerFlags = field(10, row.viewer, previous?.viewerFlags),
                chapterFlags = previous?.chapterFlags ?: DEFAULT_CHAPTER_FLAGS,
                customCover = cover?.let { stamps.field(13, it.file, previous?.customCover) }
                    ?: previous?.customCover
                    ?: Stamped(null, Stamped.UNKNOWN_EDIT),
                metadata = EntryMetadata(
                    title = row.title,
                    author = row.author,
                    artist = row.artist,
                    description = row.description,
                    genres = row.genre.orEmpty(),
                    status = row.status,
                    // Where this device keeps a local title's pictures
                    thumbnailUrl = row.thumbnail_url.takeUnless { row.isLocal },
                    backgroundUrl = row.background_url.takeUnless { row.isLocal },
                ),
                sourceName = row.source_name?.takeIf { StubSource.isKnownName(it) } ?: previous?.sourceName,
                // Stand-ins would replace the source's details on every device that creates the entry from the record
                details = if (row.placeholder_details) {
                    previous?.details
                } else {
                    EntryDetails(
                        memo = row.memo,
                        updateStrategy = UpdateStrategyColumnAdapter.encode(row.update_strategy),
                    )
                },
                returned = returned(row.favorite, replaced, stamps.editedAt(5)) ?: previous?.returned
                    ?: Stamped(false, Stamped.UNKNOWN_EDIT),
                sourceMerge = if (row.merged_by_source) {
                    EntrySourceMerge(listedKeys.map { (_, listedKey) -> listedKey })
                } else {
                    previous?.sourceMerge
                },
                contentRating = row.content_rating?.toInt() ?: previous?.contentRating,
                suggestedReadingMode = row.suggested_reading_mode?.toInt() ?: previous?.suggestedReadingMode,
                alternativeTitles = row.alternative_titles.ifEmpty { previous?.alternativeTitles.orEmpty() },
                language = row.language ?: previous?.language,
                originalLanguage = row.original_language ?: previous?.originalLanguage,
                singleChapter = row.single_chapter,
                length = row.length ?: previous?.length,
                rating =
                row.rating_score?.let { EntryRating(it.toInt(), row.rating_votes?.toInt()) } ?: previous?.rating,
                facts = row.facts.ifEmpty { previous?.facts.orEmpty() },
                links = row.links.ifEmpty { previous?.links.orEmpty() },
            )
        }
    }

    /**
     * The entry's return, when the edit [editedAt] put it in the library or moved it here, after the replacement
     * [replaced] that still holds: the person added it back, migrated back to it or moved it back. Only an edit of
     * this device's counts: sync's own writes aren't captured, and a restore's are stamped when its backup was made.
     */
    private fun returned(
        favorite: Boolean,
        replaced: StandingReplacement?,
        editedAt: HybridTimestamp?,
    ): Stamped<Boolean>? {
        if (!favorite || replaced == null || !replaced.holds || editedAt == null) return null
        return Stamped(true, editedAt).takeIf { editedAt > replaced.payload.replacement.at }
    }

    override fun merge(local: EntryPayload, incoming: EntryPayload) = local.copy(
        favorite = latest(local.favorite, incoming.favorite),
        dateAdded = latest(local.dateAdded, incoming.dateAdded),
        displayName = latest(local.displayName, incoming.displayName),
        notes = latest(local.notes, incoming.notes),
        libraryPinned = latest(local.libraryPinned, incoming.libraryPinned),
        viewerFlags = latest(local.viewerFlags, incoming.viewerFlags),
        chapterFlags = latest(local.chapterFlags, incoming.chapterFlags),
        metadata = fieldOfNewer(serializer, local, incoming) { it.metadata },
        customCover = latest(local.customCover, incoming.customCover),
        // A record from a device that doesn't know the name, the details, the age rating, the suggested reading mode,
        // the other names, the languages, the length, the source's rating, facts or links, or holds only stand-ins for
        // the details, never takes them away
        sourceName = fieldOfNewer(serializer, local, incoming) { it.sourceName }
            ?: local.sourceName
            ?: incoming.sourceName,
        details = fieldOfNewer(serializer, local, incoming) { it.details } ?: local.details ?: incoming.details,
        returned = latest(local.returned, incoming.returned),
        // As the details: a device that doesn't know of merged entries never takes the listing away
        sourceMerge = fieldOfNewer(serializer, local, incoming) { it.sourceMerge }
            ?: local.sourceMerge
            ?: incoming.sourceMerge,
        contentRating = fieldOfNewer(serializer, local, incoming) { it.contentRating }
            ?: local.contentRating
            ?: incoming.contentRating,
        suggestedReadingMode = fieldOfNewer(serializer, local, incoming) { it.suggestedReadingMode }
            ?: local.suggestedReadingMode
            ?: incoming.suggestedReadingMode,
        alternativeTitles = fieldOfNewer(serializer, local, incoming) { it.alternativeTitles }
            .ifEmpty { local.alternativeTitles.ifEmpty { incoming.alternativeTitles } },
        language = fieldOfNewer(serializer, local, incoming) { it.language } ?: local.language ?: incoming.language,
        originalLanguage = fieldOfNewer(serializer, local, incoming) { it.originalLanguage }
            ?: local.originalLanguage
            ?: incoming.originalLanguage,
        singleChapter = fieldOfNewer(serializer, local, incoming) { it.singleChapter }
            ?: local.singleChapter
            ?: incoming.singleChapter,
        length = fieldOfNewer(serializer, local, incoming) { it.length } ?: local.length ?: incoming.length,
        rating = fieldOfNewer(serializer, local, incoming) { it.rating } ?: local.rating ?: incoming.rating,
        facts = fieldOfNewer(serializer, local, incoming) { it.facts }
            .ifEmpty { local.facts.ifEmpty { incoming.facts } },
        links = fieldOfNewer(serializer, local, incoming) { it.links }
            .ifEmpty { local.links.ifEmpty { incoming.links } },
    )

    /** [payload] with its place in the library edited now, so it outweighs the removal it was kept from. */
    internal fun kept(payload: EntryPayload, at: HybridTimestamp) = payload.copy(
        favorite = Stamped(payload.favorite.value, at),
        dateAdded = Stamped(payload.dateAdded.value, at),
        libraryPinned = Stamped(payload.libraryPinned.value, at),
    )

    /** Only titles outside the Library have their rows deleted, so one whose place there changed right before left it. */
    override fun withoutRow(previous: EntryPayload, stamps: FieldStamps): EntryPayload {
        val left = stamps.editedAt(5)?.takeIf { previous.favorite.value } ?: return previous
        return previous.copy(favorite = Stamped(false, left))
    }

    override fun syncsOn(choices: ChoiceSet, payload: EntryPayload) =
        payload.source != LOCAL_SOURCE_REFERENCE || choices.syncs(DataGroup.LOCAL_SOURCE)

    override fun fileSetAt(payload: EntryPayload) = payload.customCover.at

    override val files: (EntryPayload) -> List<FileReference> = { payload ->
        listOfNotNull(payload.customCover.value?.reference(FileCategory.COVER))
    }

    /**
     * Writes the person's fields, and the source's metadata and details only into a row it creates: a device that has
     * the row keeps those of its own refreshes, but takes the record's details in place of stand-ins a record without
     * them left (`entries_placeholder_details`). The source's name is stored for a source no extension here named. The
     * custom cover is put in place after the transaction, fetched first when no file here holds it. An entry another
     * one replaced stays out of the library, and its changes carry over to the replacement instead, until the person
     * brings it back ([EntryPayload.returned]). An entry moved to another profile has no row of its own any more, as
     * after moving it here, so its record makes none until it moves back. An entry of the local source takes everything
     * but its place in the library, and gets a row made only where the account keeps the title. A merged entry takes the
     * titles its source listed from the record where this device hasn't refreshed it yet, and holds them once in the
     * Library ([applySourceMerge]).
     */
    override suspend fun apply(writes: LocalWrites, key: String, payload: EntryPayload): ApplyOutcome {
        if (writes.database.movedTo(key) != null) return ApplyOutcome.Applied(null)
        val profileId = writes.profileId(payload.profileUuid).idOr { return it }
        // Waits for the listed titles it lacks, which are its parents; one deleted here is left out
        val listedIds = payload.sourceMerge?.listing?.mapNotNull { listedKey ->
            when (val listed = writes.entryId(listedKey)) {
                is Resolved.Found -> listed.id
                is Resolved.Missing -> return ApplyOutcome.WaitsFor(listed.key)
                Resolved.Gone -> null
            }
        }
        val source = writes.sourceKey(payload.source)
        val queries = writes.database.sync_applyQueries
        if (payload.source == LOCAL_SOURCE_REFERENCE) return applyLocal(writes, key, profileId, source, payload)
        payload.sourceName?.let { queries.nameSource(source, it) }
        val favorite = payload.favorite.value && writes.database.replacementOf(key) == null
        val pinned = payload.libraryPinned.value && favorite
        val existing = queries.entryId(profileId, source, payload.url, payload.type).awaitAsOneOrNull()
        val details = payload.details
        val entryId = if (existing == null) {
            insert(writes, key, profileId, source, payload, favorite, dateAdded = payload.dateAdded.value)
        } else {
            if (details != null && queries.entryHoldsPlaceholderDetails(existing).awaitAsOne()) {
                queries.fillEntryDetails(
                    memo = details.memo,
                    updateStrategy = UpdateStrategyColumnAdapter.decode(details.updateStrategy),
                    entryId = existing,
                ).await()
            }
            queries.updateEntry(
                favorite = favorite,
                dateAdded = payload.dateAdded.value,
                displayName = payload.displayName.value,
                notes = payload.notes.value,
                libraryPinned = pinned,
                viewer = payload.viewerFlags.value,
                entryId = existing,
            )
            existing
        }
        writes.database.want(FileOwner.CustomCover(entryId), payload.customCover.value)
        listedIds?.let { writes.applySourceMerge(profileId, entryId, favorite, it) }
        return ApplyOutcome.Applied(ref(entryId))
    }

    private suspend fun applyLocal(
        writes: LocalWrites,
        key: String,
        profileId: Long,
        source: Long,
        payload: EntryPayload,
    ): ApplyOutcome {
        val queries = writes.database.sync_applyQueries
        val existing = queries.entryId(profileId, source, payload.url, payload.type).awaitAsOneOrNull()
        if (existing != null) {
            queries.updateLocalEntry(
                displayName = payload.displayName.value,
                notes = payload.notes.value,
                libraryPinned = if (payload.libraryPinned.value) 1 else 0,
                viewer = payload.viewerFlags.value,
                entryId = existing,
            )
            return ApplyOutcome.Applied(ref(existing))
        }
        val kept = writes.database.sync_local_sourceQueries.titleExists(payload.type, payload.url).awaitAsOne()
        if (!kept) return ApplyOutcome.Applied(null)
        return ApplyOutcome.Applied(
            ref(insert(writes, key, profileId, source, payload, favorite = false, dateAdded = 0)),
        )
    }

    private suspend fun insert(
        writes: LocalWrites,
        key: String,
        profileId: Long,
        source: Long,
        payload: EntryPayload,
        favorite: Boolean,
        dateAdded: Long,
    ): Long {
        val queries = writes.database.sync_applyQueries
        val metadata = payload.metadata
        val details = payload.details
        return queries.insertEntry(
            profileId = profileId,
            source = source,
            url = payload.url,
            type = payload.type,
            title = metadata.title,
            author = metadata.author,
            artist = metadata.artist,
            description = metadata.description,
            genre = metadata.genres,
            status = metadata.status,
            thumbnailUrl = metadata.thumbnailUrl,
            backgroundUrl = metadata.backgroundUrl,
            contentRating = payload.contentRating?.toLong(),
            suggestedReadingMode = payload.suggestedReadingMode?.toLong(),
            alternativeTitles = payload.alternativeTitles,
            language = payload.language,
            originalLanguage = payload.originalLanguage,
            singleChapter = payload.singleChapter ?: false,
            length = payload.length,
            ratingScore = payload.rating?.score?.toLong(),
            ratingVotes = payload.rating?.votes?.toLong(),
            facts = payload.facts,
            links = payload.links,
            favorite = favorite,
            dateAdded = dateAdded,
            displayName = payload.displayName.value,
            notes = payload.notes.value,
            libraryPinned = payload.libraryPinned.value && favorite,
            viewer = payload.viewerFlags.value,
            chapterFlags = writes.database.recordedChapterFlags(key) ?: Entry.DEFAULT_CHAPTER_FLAGS,
            memo = details?.memo ?: JsonObject.EMPTY,
            updateStrategy = UpdateStrategyColumnAdapter.decode(details?.updateStrategy ?: 0),
        ).awaitAsOne().also { if (details == null) queries.notePlaceholderEntryDetails(it) }
    }

    private val NOT_IN_LIBRARY = Stamped(false, Stamped.UNKNOWN_EDIT)
    private val NEVER_ADDED = Stamped(0L, Stamped.UNKNOWN_EDIT)
    private val DEFAULT_CHAPTER_FLAGS = Stamped(Entry.DEFAULT_CHAPTER_FLAGS, Stamped.UNKNOWN_EDIT)
}

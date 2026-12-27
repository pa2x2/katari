package app.katari.sync.client.kind.replacement

import app.katari.sync.client.kind.entry.EntryPayload
import app.katari.sync.client.kind.entrychoice.ChapterViewPayload
import app.katari.sync.protocol.clock.HybridTimestamp
import app.katari.sync.records.payload.Stamped
import tachiyomi.domain.entry.migration.MigrationLibraryFields

/**
 * The entry a migration turned down by an answer had migrated to, left in the library as if that migration had never
 * been made: as it was before it, [before], when it was in the library then; otherwise out of it, as migrating away
 * from an entry leaves that ([MigrationLibraryFields.replaced]). What changes is stamped [at], the answer.
 */
internal fun EntryPayload.withoutMigration(before: LibraryState, at: HybridTimestamp): EntryPayload {
    val restored = if (before.favorite) before.fields() else libraryFields().replaced()
    fun <T> Stamped<T>.restoredTo(value: T) = if (value == this.value) this else Stamped(value, at)
    return copy(
        favorite = favorite.restoredTo(restored.favorite),
        libraryPinned = libraryPinned.restoredTo(restored.libraryPinned),
        dateAdded = dateAdded.restoredTo(restored.dateAdded),
        notes = notes.restoredTo(restored.notes),
    )
}

/**
 * The entry a migration kept by an answer had migrated to, with its library state stamped [at] wherever turning that
 * migration down would change it ([withoutMigration]). An answer that turned it down on another device before then
 * loses to this one there, and one given after it wins, so the later of two answers decides the entry, as it decides
 * the replacement.
 */
internal fun EntryPayload.withMigrationKept(before: LibraryState, at: HybridTimestamp): EntryPayload {
    val turnedDown = withoutMigration(before, at)
    fun <T> Stamped<T>.keptOver(turned: Stamped<T>) = if (turned.value == value) this else Stamped(value, at)
    return copy(
        favorite = favorite.keptOver(turnedDown.favorite),
        libraryPinned = libraryPinned.keptOver(turnedDown.libraryPinned),
        dateAdded = dateAdded.keptOver(turnedDown.dateAdded),
        notes = notes.keptOver(turnedDown.notes),
    )
}

/**
 * The chapter list's display and filters of the entry a migration had migrated to, once an answer kept the migration
 * ([kept]) or turned it down, by the rules of [withMigrationKept] and [withoutMigration]; null where that leaves them.
 */
internal fun ChapterViewPayload.answered(
    before: LibraryState,
    kept: Boolean,
    at: HybridTimestamp,
): ChapterViewPayload? {
    if (!before.favorite || flags.value == before.chapterFlags) return null
    return copy(flags = Stamped(if (kept) flags.value else before.chapterFlags, at))
}

private fun EntryPayload.libraryFields() =
    MigrationLibraryFields(favorite.value, libraryPinned.value, chapterFlags.value, dateAdded.value, notes.value)

private fun LibraryState.fields() = MigrationLibraryFields(favorite, libraryPinned, chapterFlags, dateAdded, notes)

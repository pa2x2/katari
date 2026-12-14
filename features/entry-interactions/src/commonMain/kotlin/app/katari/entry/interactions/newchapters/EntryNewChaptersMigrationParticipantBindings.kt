package app.katari.entry.interactions.newchapters

import app.katari.entry.interactions.durable.EntryDurableParticipant
import app.katari.entry.interactions.migration.consequence.EntryMigrationDurableEvent
import app.katari.entry.interactions.newchapters.migration.EntryNewChaptersMigrationParticipant
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import tachiyomi.domain.entry.repository.EntryNewChapterModesRepository

/**
 * A series' own new-chapter choices' part in migrations, apart from the feature so a host without migrations can take
 * the feature alone.
 */
@ContributesTo(AppScope::class)
@BindingContainer
object EntryNewChaptersMigrationParticipantBindings {
    @Provides
    @IntoSet
    internal fun migrationDurableParticipant(
        modes: EntryNewChapterModesRepository,
    ): EntryDurableParticipant<EntryMigrationDurableEvent> = EntryNewChaptersMigrationParticipant(modes)
}

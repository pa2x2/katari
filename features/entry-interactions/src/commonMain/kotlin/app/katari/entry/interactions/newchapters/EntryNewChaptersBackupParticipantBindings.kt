package app.katari.entry.interactions.newchapters

import app.katari.entry.interactions.newchapters.backup.EntryNewChaptersBackupParticipant
import app.katari.entry.interactions.persistence.backup.EntryBackupStateParticipant
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import tachiyomi.domain.entry.repository.EntryNewChapterModesRepository

/**
 * A series' own new-chapter choices' part in backups, apart from the feature so a host without backups can take the
 * feature alone.
 */
@ContributesTo(AppScope::class)
@BindingContainer
object EntryNewChaptersBackupParticipantBindings {
    @Provides
    @IntoSet
    internal fun backupState(modes: EntryNewChapterModesRepository): EntryBackupStateParticipant =
        EntryNewChaptersBackupParticipant(modes)
}

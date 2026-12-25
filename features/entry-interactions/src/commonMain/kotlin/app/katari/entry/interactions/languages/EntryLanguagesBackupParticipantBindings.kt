package app.katari.entry.interactions.languages

import app.katari.entry.interactions.languages.backup.EntryLanguagesBackupParticipant
import app.katari.entry.interactions.persistence.backup.EntryBackupStateParticipant
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import tachiyomi.domain.entry.repository.EntryLanguageRepository

/** The languages chosen for a series' part in backups. */
@ContributesTo(AppScope::class)
@BindingContainer
object EntryLanguagesBackupParticipantBindings {
    @Provides
    @IntoSet
    internal fun backupState(languages: EntryLanguageRepository): EntryBackupStateParticipant =
        EntryLanguagesBackupParticipant(languages)
}

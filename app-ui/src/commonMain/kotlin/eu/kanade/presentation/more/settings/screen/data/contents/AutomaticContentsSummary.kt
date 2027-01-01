package eu.kanade.presentation.more.settings.screen.data.contents

import androidx.compose.runtime.Composable
import tachiyomi.domain.backup.model.AutomaticBackupContents
import tachiyomi.domain.backup.model.BackupOptions
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.stringResource

/** What automatic backups hold, in short: how many of the [profiles] and of the parts a backup can hold. */
@Composable
fun automaticContentsSummary(contents: AutomaticBackupContents, profiles: List<BackupProfile>): String {
    // The options' labels ask a question each, so the parts are counted rather than named
    val entries = (BackupOptions.libraryOptions + BackupOptions.settingsOptions).filter { it.enabled(contents.options) }
    val included = entries.count { it.getter(contents.options) }
    val parts = when {
        !contents.options.canCreate() -> stringResource(MR.strings.backup_contents_nothing)
        included == entries.size -> stringResource(MR.strings.everything)
        else -> stringResource(MR.strings.backup_contents_parts, included, entries.size)
    }
    if (profiles.isEmpty()) return parts
    val includedProfiles = profiles.count { it.id !in contents.excludedProfileIds }
    return listOf(stringResource(MR.strings.backup_contents_profiles, includedProfiles, profiles.size), parts)
        .joinToLine()
}

/** Whether automatic backups hold anything at all with these [contents]. */
fun AutomaticBackupContents.holdsAnything(profiles: List<BackupProfile>): Boolean =
    options.canCreate() && (profiles.isEmpty() || profiles.any { it.id !in excludedProfileIds })

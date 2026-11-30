package eu.kanade.presentation.more.settings.screen.data.contents

import androidx.compose.runtime.Composable
import tachiyomi.domain.backup.model.AutomaticBackupContents
import tachiyomi.domain.backup.model.BackupOptions
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** What automatic backups hold, in short: how many of the [profiles] and which parts they leave out. */
@Composable
fun automaticContentsSummary(contents: AutomaticBackupContents, profiles: List<BackupProfile>): String {
    val entries = BackupOptions.libraryOptions + BackupOptions.settingsOptions
    val left = entries.filter { it.enabled(contents.options) && !it.getter(contents.options) }
    val parts = when {
        !contents.options.canCreate() -> stringResource(MR.strings.backup_contents_nothing)
        left.isEmpty() -> stringResource(MR.strings.backup_contents_everything)
        else -> stringResource(
            MR.strings.backup_contents_except,
            left.map { stringResource(it.label) }.joinToString(", "),
        )
    }
    if (profiles.isEmpty()) return parts
    val included = profiles.count { it.id !in contents.excludedProfileIds }
    return listOf(stringResource(MR.strings.backup_contents_profiles, included, profiles.size), parts)
        .joinToString(" · ")
}

/** Whether automatic backups hold anything at all with these [contents]. */
fun AutomaticBackupContents.holdsAnything(profiles: List<BackupProfile>): Boolean =
    options.canCreate() && (profiles.isEmpty() || profiles.any { it.id !in excludedProfileIds })

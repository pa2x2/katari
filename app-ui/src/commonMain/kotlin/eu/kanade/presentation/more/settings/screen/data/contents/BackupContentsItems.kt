package eu.kanade.presentation.more.settings.screen.data.contents

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import app.katari.presentation.kit.layout.RowListScope
import app.katari.presentation.kit.list.CheckRow
import app.katari.profiles.core.Profile
import app.katari.profiles.core.ProfileManager
import app.katari.profiles.ui.components.ProfileCheckRow
import eu.kanade.presentation.more.settings.screen.data.BackupSection
import tachiyomi.domain.backup.model.BackupOptions
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** A profile a backup can hold; profiles are listed only when there is more than one. */
@Immutable
data class BackupProfile(
    val id: Long,
    val name: String,
    val colorSeed: Long,
    val isArchived: Boolean,
    val isLocked: Boolean,
)

/** The profiles a backup's checklist lists, archived ones last; none when there is only one. */
fun backupProfiles(profileManager: ProfileManager): List<BackupProfile> = profileManager.profiles.value
    .takeIf { it.size > 1 }
    .orEmpty()
    .sortedBy(Profile::isArchived)
    .map { profile ->
        BackupProfile(
            id = profile.id,
            name = profile.name,
            colorSeed = profile.colorSeed,
            isArchived = profile.isArchived,
            isLocked = profileManager.profileRequiresAuthNow(profile.id),
        )
    }

/**
 * The checklist of what a backup holds: its profiles, library and settings. Create backup and automatic backups' What's
 * included both show it. [lockedLabel] is what a locked profile says about it, where that matters.
 */
fun RowListScope.backupContentsItems(
    profiles: List<BackupProfile>,
    selectedProfileIds: Set<Long>,
    options: BackupOptions,
    onProfileChange: (id: Long, selected: Boolean) -> Unit,
    onOptionChange: (BackupOptions) -> Unit,
    lockedLabel: (@Composable () -> String)? = null,
) {
    if (profiles.isNotEmpty()) {
        item {
            BackupSection(
                title = stringResource(MR.strings.profiles_title),
                rows = profiles.map { profile ->
                    @Composable {
                        ProfileCheckRow(
                            name = profile.name,
                            colorSeed = profile.colorSeed,
                            isLocked = profile.isLocked,
                            checked = profile.id in selectedProfileIds,
                            onCheckedChange = { onProfileChange(profile.id, it) },
                            subtitle = when {
                                profile.isLocked && lockedLabel != null -> lockedLabel()
                                profile.isArchived -> stringResource(MR.strings.profiles_archived)
                                else -> null
                            },
                        )
                    }
                },
            )
        }
    }
    item {
        BackupSection(
            title = stringResource(MR.strings.label_library),
            rows = optionRows(BackupOptions.libraryOptions, options, onOptionChange),
        )
    }
    item {
        BackupSection(
            title = stringResource(MR.strings.label_settings),
            rows = optionRows(BackupOptions.settingsOptions, options, onOptionChange),
        )
    }
}

private fun optionRows(
    entries: List<BackupOptions.Entry>,
    options: BackupOptions,
    onOptionChange: (BackupOptions) -> Unit,
): List<@Composable () -> Unit> = entries.map { entry ->
    @Composable {
        CheckRow(
            title = stringResource(entry.label),
            checked = entry.getter(options),
            onCheckedChange = { onOptionChange(entry.setter(options, it)) },
            enabled = entry.enabled(options),
        )
    }
}

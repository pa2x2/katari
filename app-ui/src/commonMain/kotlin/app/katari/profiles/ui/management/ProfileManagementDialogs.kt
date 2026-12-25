package app.katari.profiles.ui.management

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.PersonRemove
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.dialog.ConfirmDialog
import app.katari.presentation.kit.dialog.Dialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.feedback.LocalAppMessages
import app.katari.profiles.core.Profile
import app.katari.profiles.core.ProfileManager
import app.katari.profiles.ui.components.ProfileNameDialog
import app.katari.profiles.ui.switcher.ProfileSwitchAway
import app.katari.profiles.ui.switcher.profileSwitchAway
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.coroutines.launch
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

sealed interface ProfileManagementDialog {
    data object Create : ProfileManagementDialog
    data class Rename(val profile: Profile) : ProfileManagementDialog
    data class Archive(val profile: Profile) : ProfileManagementDialog
    data class Delete(val profile: Profile) : ProfileManagementDialog
}

/**
 * Shows [dialog] and carries out what it confirms; [onDismissRequest] closes it, also after a confirmed change. While
 * [syncLinked], deleting a profile says it goes from every linked device too, as sync deletes it there.
 */
@Composable
fun ProfileManagementDialogs(
    dialog: ProfileManagementDialog?,
    profiles: List<Profile>,
    profileManager: ProfileManager,
    syncLinked: Boolean,
    onDismissRequest: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val leaving = metroViewModel<ProfileLeavingViewModel>()
    when (dialog) {
        null -> Unit
        ProfileManagementDialog.Create -> {
            ProfileNameDialog(
                title = stringResource(MR.strings.profiles_add_profile),
                suggestion = "",
                existingProfiles = profiles,
                note = stringResource(MR.strings.profiles_add_sources_off),
                onDismissRequest = onDismissRequest,
                onConfirm = { name ->
                    scope.launch {
                        runCatching { profileManager.createProfile(name) }.onSuccess { onDismissRequest() }
                    }
                },
            )
        }
        is ProfileManagementDialog.Rename -> {
            ProfileNameDialog(
                title = stringResource(MR.strings.profiles_rename_profile),
                suggestion = dialog.profile.name,
                existingProfiles = profiles,
                originalProfileId = dialog.profile.id,
                onDismissRequest = onDismissRequest,
                onConfirm = { name ->
                    scope.launch {
                        runCatching { profileManager.renameProfile(dialog.profile.id, name) }
                            .onSuccess { onDismissRequest() }
                    }
                },
            )
        }
        is ProfileManagementDialog.Archive -> {
            val switchAway = profileSwitchAway(dialog.profile.uuid)
            ConfirmDialog(
                title = stringResource(MR.strings.profiles_archive_profile),
                text = stringResource(MR.strings.profiles_archive_profile_confirmation, dialog.profile.name)
                    .withSwitch(switchAway),
                confirmLabel = stringResource(MR.strings.action_archive),
                onDismissRequest = onDismissRequest,
                onConfirm = {
                    leaving.archive(dialog.profile, switchAway?.switch)
                    onDismissRequest()
                },
            )
        }
        is ProfileManagementDialog.Delete -> DeleteProfileDialog(dialog.profile, leaving, syncLinked, onDismissRequest)
    }
}

/** Says what goes with [profile] and, until it is archived, offers that instead, as it can be undone. */
@Composable
private fun DeleteProfileDialog(
    profile: Profile,
    leaving: ProfileLeavingViewModel,
    syncLinked: Boolean,
    onDismissRequest: () -> Unit,
) {
    val switchAway = profileSwitchAway(profile.uuid)
    val deleting by leaving.deleting.collectAsState()
    val messages = LocalAppMessages.current
    val failedText = stringResource(MR.strings.internal_error)
    val text = stringResource(
        if (syncLinked) MR.strings.profiles_delete_text_synced else MR.strings.profiles_delete_text,
    )
    Dialog(
        onDismissRequest = onDismissRequest,
        title = stringResource(MR.strings.delete_named_title, profile.name),
        icon = MaterialSymbols.Rounded.PersonRemove,
        confirm = DialogAction(
            label = stringResource(MR.strings.action_delete),
            onClick = {
                leaving.delete(profile, switchAway?.switch) { failed ->
                    onDismissRequest()
                    if (failed) messages.show(failedText)
                }
            },
            destructive = true,
            loading = deleting,
        ),
        neutral = if (profile.isArchived) {
            null
        } else {
            DialogAction(
                label = stringResource(MR.strings.profiles_archive_instead),
                onClick = {
                    leaving.archive(profile, switchAway?.switch)
                    onDismissRequest()
                },
                enabled = !deleting,
            )
        },
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onDismissRequest),
    ) {
        Text(text.withSwitch(switchAway))
    }
}

/** Adds that Katari first opens another profile, where [switchAway] is due. */
@Composable
private fun String.withSwitch(switchAway: ProfileSwitchAway?): String = if (switchAway == null) {
    this
} else {
    "$this ${stringResource(MR.strings.sync_profile_remove_open, switchAway.to.name)}"
}

package app.katari.profiles.ui.management

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.PersonRemove
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.dialog.ConfirmDialog
import app.katari.presentation.kit.dialog.Dialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.feedback.LocalAppMessages
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.profiles.core.Profile
import app.katari.profiles.core.ProfileManager
import app.katari.profiles.ui.components.ProfileNameDialog
import app.katari.profiles.ui.switcher.ProfileSwitchAway
import app.katari.profiles.ui.switcher.profileSwitchAway
import app.katari.sync.ui.guide.SyncGuide
import app.katari.sync.ui.guide.rememberOpenSyncGuide
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.coroutines.launch
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

sealed interface ProfileManagementDialog {
    data object Create : ProfileManagementDialog
    data class Rename(val profile: Profile) : ProfileManagementDialog
    data class Archive(val profile: Profile) : ProfileManagementDialog

    /** Takes [profile] off this device; the account and its other devices keep it. */
    data class RemoveHere(val profile: Profile) : ProfileManagementDialog

    /** Deletes [profile], [everywhere] saying whether sync deletes it on the account's other devices too. */
    data class Delete(val profile: Profile, val everywhere: Boolean) : ProfileManagementDialog
}

/** Shows [dialog] and carries out what it confirms; [onDismissRequest] closes it, also after a confirmed change. */
@Composable
fun ProfileManagementDialogs(
    dialog: ProfileManagementDialog?,
    profiles: List<Profile>,
    profileManager: ProfileManager,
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
        is ProfileManagementDialog.RemoveHere -> RemoveProfileHereDialog(dialog.profile, leaving, onDismissRequest)
        is ProfileManagementDialog.Delete ->
            DeleteProfileDialog(dialog.profile, dialog.everywhere, leaving, onDismissRequest)
    }
}

/** Says what goes with [profile] and, until it is archived, offers that instead, as it can be undone. */
@Composable
private fun DeleteProfileDialog(
    profile: Profile,
    everywhere: Boolean,
    leaving: ProfileLeavingViewModel,
    onDismissRequest: () -> Unit,
) {
    val switchAway = profileSwitchAway(profile.uuid)
    val deleting by leaving.removing.collectAsState()
    val onFinished = closingWhenFinished(onDismissRequest)
    val text = stringResource(
        if (everywhere) MR.strings.profiles_delete_text_synced else MR.strings.profiles_delete_text,
    )
    Dialog(
        onDismissRequest = onDismissRequest,
        title = stringResource(MR.strings.delete_named_title, profile.name),
        icon = MaterialSymbols.Rounded.PersonRemove,
        confirm = DialogAction(
            label = stringResource(MR.strings.action_delete),
            onClick = {
                leaving.delete(profile, switchAway?.switch, onFinished)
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

@Composable
private fun RemoveProfileHereDialog(
    profile: Profile,
    leaving: ProfileLeavingViewModel,
    onDismissRequest: () -> Unit,
) {
    val switchAway = profileSwitchAway(profile.uuid)
    val removing by leaving.removing.collectAsState()
    val onFinished = closingWhenFinished(onDismissRequest)
    val unsent by produceState<ProfileLeavingViewModel.UnsentChanges?>(null, profile.uuid) {
        value = leaving.unsentOf(profile)
    }
    val openGuide = rememberOpenSyncGuide()
    Dialog(
        onDismissRequest = onDismissRequest,
        title = stringResource(MR.strings.sync_profile_remove_title, profile.name),
        icon = MaterialSymbols.Rounded.PersonRemove,
        confirm = DialogAction(
            label = stringResource(MR.strings.action_remove),
            onClick = { leaving.removeHere(profile, switchAway?.switch, onFinished) },
            destructive = true,
            loading = removing,
        ),
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onDismissRequest),
        learnMore = { openGuide("${SyncGuide.CHOOSING_WHAT_SYNCS}#remove-profile") },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m)) {
            unsent?.let {
                Text(
                    pluralStringResource(MR.plurals.sync_unsent_warning, it.count, it.count, it.server),
                    tone = ContentTone.Warning,
                )
            }
            Text(stringResource(MR.strings.sync_profile_remove_text, profile.name).withSwitch(switchAway))
        }
    }
}

/** Closes the dialog once the profile is gone, or with a message when that failed. */
@Composable
private fun closingWhenFinished(onDismissRequest: () -> Unit): (failed: Boolean) -> Unit {
    val messages = LocalAppMessages.current
    val failedText = stringResource(MR.strings.internal_error)
    return { failed ->
        onDismissRequest()
        if (failed) messages.show(failedText)
    }
}

/** Adds that Katari first opens another profile, where [switchAway] is due. */
@Composable
private fun String.withSwitch(switchAway: ProfileSwitchAway?): String = if (switchAway == null) {
    this
} else {
    "$this ${stringResource(MR.strings.sync_profile_remove_open, switchAway.to.name)}"
}

package eu.kanade.tachiyomi.ui.browse.feed.manage

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.katari.missingextensions.ui.installStepText
import app.katari.presentation.kit.content.TonedSpan
import app.katari.presentation.kit.feedback.MessageAction
import app.katari.presentation.kit.theme.ContentTone
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import eu.kanade.presentation.browse.components.ExtensionTrustDialog
import eu.kanade.tachiyomi.extension.model.Extension
import eu.kanade.tachiyomi.extension.model.InstallStep
import eu.kanade.tachiyomi.ui.entry.missingsource.MissingSourceCause
import eu.kanade.tachiyomi.ui.entry.missingsource.MissingSourceViewModel
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * What a Manage feeds row says and offers while its feed's source is missing, as Turn on does for a source that's off:
 * [action] trusts its installed extension, or installs one a store lists where the platform installs extensions. Both
 * work as for an entry whose source is missing, so an install goes on after the sheet closes; meanwhile [state] says how
 * far it got.
 */
internal class NotInstalledSourceFix(
    val state: TonedSpan,
    /** Null where nothing brings the source back, while it installs, and once it has. */
    val action: MessageAction?,
)

@Composable
internal fun notInstalledSourceFix(sourceId: Long): NotInstalledSourceFix {
    val model = assistedMetroViewModel<MissingSourceViewModel, MissingSourceViewModel.Factory>(
        key = "missing-source-$sourceId",
    ) {
        create(sourceId)
    }
    val extension = (model.cause.collectAsStateWithLifecycle().value as? MissingSourceCause.NotLoaded)?.extension
    val untrusted = extension?.takeIf { it.reason is Extension.NotLoaded.Reason.Untrusted }
    val listing by model.listing.collectAsStateWithLifecycle()
    val step by model.installStep.collectAsStateWithLifecycle()
    val installed = step == InstallStep.Installed
    val stepText = installStepText(installed, step)
    val state = when {
        stepText != null -> TonedSpan(stepText, ContentTone.Secondary, keepWhole = true)
        step is InstallStep.Error -> TonedSpan(stringResource(MR.strings.ext_install_error), ContentTone.Error, true)
        untrusted != null -> TonedSpan(stringResource(MR.strings.ext_untrusted), ContentTone.Warning, keepWhole = true)
        extension != null -> TonedSpan(stringResource(MR.strings.ext_not_loaded), ContentTone.Warning, keepWhole = true)
        else -> TonedSpan(stringResource(MR.strings.source_missing), ContentTone.Warning, keepWhole = true)
    }
    var trusting by rememberSaveable { mutableStateOf(false) }
    if (trusting && untrusted != null) {
        ExtensionTrustDialog(
            onClickConfirm = { model.trust(untrusted) },
            onClickDismiss = { model.uninstall(untrusted) },
            onDismissRequest = { trusting = false },
        )
    }
    val action = when {
        untrusted != null -> MessageAction(stringResource(MR.strings.ext_trust)) { trusting = true }
        else ->
            listing
                ?.takeIf { model.isOffered && step.isCompleted() && !installed }
                ?.let { found -> MessageAction(stringResource(MR.strings.action_install)) { model.install(found) } }
    }
    return NotInstalledSourceFix(state, action)
}

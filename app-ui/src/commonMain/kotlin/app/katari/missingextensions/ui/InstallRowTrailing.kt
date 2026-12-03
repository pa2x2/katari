package app.katari.missingextensions.ui

import androidx.compose.runtime.Composable
import app.katari.presentation.kit.theme.ContentTone
import eu.kanade.presentation.browse.components.ExtensionWarningPill
import eu.kanade.presentation.browse.components.InstallPromptButton
import eu.kanade.presentation.browse.components.label
import eu.kanade.tachiyomi.extension.model.Extension
import eu.kanade.tachiyomi.extension.model.InstallStep
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * What an install row shows at its end: the way back to the system's prompt its install waits on, its failure, or else
 * the content warning of [listing].
 */
@Composable
internal fun InstallRowTrailing(listing: Extension.Available, step: InstallStep?, onShowPrompt: () -> Unit) {
    when {
        step == InstallStep.AwaitingConfirmation -> InstallPromptButton(onClick = onShowPrompt)
        step is InstallStep.Error -> ExtensionWarningPill(
            stringResource(MR.strings.ext_install_error),
            ContentTone.Error,
        )
        else -> listing.contentWarning.label?.takeIf { it.onRows }?.let {
            ExtensionWarningPill(stringResource(it.title), it.tone)
        }
    }
}

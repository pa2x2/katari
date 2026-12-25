package app.katari.entry.interactions.viewer.missingsource

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.katari.core.platform.currentPlatformContext
import app.katari.entry.ui.extension.ExtensionTrustDialog
import app.katari.entry.ui.extension.installStepText
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Download
import app.katari.icons.materialsymbols.rounded.VerifiedUser
import app.katari.presentation.kit.feedback.ProblemAction
import eu.kanade.tachiyomi.extension.missing.MissingSourceCause
import eu.kanade.tachiyomi.extension.model.InstallStep
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.connectionProblemMessage
import tachiyomi.presentation.core.i18n.stringResource

/**
 * What the page of a chapter without its source says and offers in place of a retry, which can't help before the source
 * is back.
 */
class MissingSourceFix internal constructor(
    /** What is wrong with the source, for a page whose heading doesn't say yet that the chapter can't open. */
    val title: String,
    val message: String,
    /** Null where nothing on the page brings the source back, and while its extension installs. */
    val action: ProblemAction?,
)

/**
 * Offers to trust the extension of [missing], or to install it from a store that lists it, and calls [onFixed] once the
 * source is back, however that came about.
 */
@Composable
fun missingSourceFix(missing: ViewedMissingSource, onFixed: () -> Unit): MissingSourceFix {
    val cause by missing.source.cause.collectAsState(missing.foundCause)
    val listing by missing.source.listing.collectAsState(null)
    val step by missing.source.installStep.collectAsState(InstallStep.Idle)
    val latestOnFixed by rememberUpdatedState(onFixed)
    LaunchedEffect(missing) {
        missing.awaitSource()
        latestOnFixed()
    }

    var trusting by rememberSaveable { mutableStateOf(false) }
    val untrusted = (cause as? MissingSourceCause.NotLoaded)?.takeIf { it.isUntrusted }?.extension
    if (trusting && untrusted != null) {
        ExtensionTrustDialog(
            extension = untrusted,
            onTrust = { missing.source.trust(untrusted) },
            onDismissRequest = { trusting = false },
        )
    }

    val context = currentPlatformContext()
    val failure = step as? InstallStep.Error
    val installFailed = stringResource(MR.strings.ext_install_error)
    return MissingSourceFix(
        title = when (val shown = cause) {
            MissingSourceCause.NotInstalled -> stringResource(MR.strings.source_missing)
            is MissingSourceCause.NotLoaded -> stringResource(
                if (shown.isUntrusted) {
                    MR.strings.missing_source_untrusted_title
                } else {
                    MR.strings.missing_source_not_loaded_title
                },
                shown.extension.name,
            )
        },
        message = installStepText(installed = step == InstallStep.Installed, step)
            ?: failure?.connection?.let {
                stringResource(MR.strings.name_value, installFailed, context.connectionProblemMessage(it))
            }
            ?: installFailed.takeIf { failure != null }
            ?: missing.message(context, cause),
        action = if (untrusted != null) {
            ProblemAction(
                stringResource(MR.strings.action_trust_extension),
                { trusting = true },
                MaterialSymbols.Rounded.VerifiedUser,
            )
        } else {
            listing?.takeIf { step.isCompleted() && step != InstallStep.Installed }?.let {
                ProblemAction(
                    stringResource(MR.strings.action_install_extension),
                    { missing.install(it) },
                    MaterialSymbols.Rounded.Download,
                )
            }
        },
    )
}

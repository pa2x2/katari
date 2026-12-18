package eu.kanade.tachiyomi.ui.browse.feed.manage

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.katari.missingextensions.ui.installStepText
import app.katari.presentation.kit.content.TonedSpan
import app.katari.presentation.kit.theme.ContentTone
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import eu.kanade.tachiyomi.extension.model.InstallStep
import eu.kanade.tachiyomi.ui.entry.missingsource.MissingSourceViewModel
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * What a Manage feeds row says and offers while its feed's source isn't installed: [install], as Turn on does for a
 * source that's off, where a store lists the extension and the platform installs extensions. It installs as an entry
 * whose source is missing does, so the install goes on after the sheet closes; meanwhile [state] says how far it got.
 */
internal class NotInstalledSourceFix(
    val state: TonedSpan,
    /** Null where nothing can install it, while it installs, and once it has. */
    val install: (() -> Unit)?,
)

@Composable
internal fun notInstalledSourceFix(sourceId: Long): NotInstalledSourceFix {
    val model = assistedMetroViewModel<MissingSourceViewModel, MissingSourceViewModel.Factory>(
        key = "missing-source-$sourceId",
    ) {
        create(sourceId)
    }
    val listing by model.listing.collectAsStateWithLifecycle()
    val step by model.installStep.collectAsStateWithLifecycle()
    val installed = step == InstallStep.Installed
    val stepText = installStepText(installed, step)
    val state = when {
        stepText != null -> TonedSpan(stepText, ContentTone.Secondary, keepWhole = true)
        step is InstallStep.Error -> TonedSpan(stringResource(MR.strings.ext_install_error), ContentTone.Error, true)
        else -> TonedSpan(stringResource(MR.strings.source_missing), ContentTone.Warning, keepWhole = true)
    }
    val install = listing
        ?.takeIf { model.isOffered && step.isCompleted() && !installed }
        ?.let { found -> { model.install(found) } }
    return NotInstalledSourceFix(state, install)
}

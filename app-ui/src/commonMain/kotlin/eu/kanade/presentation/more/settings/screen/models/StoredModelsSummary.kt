package eu.kanade.presentation.more.settings.screen.models

import androidx.compose.runtime.Composable
import app.katari.model.artifacts.ui.state.formatModelArtifactSize
import app.katari.model.artifacts.ui.usage.StoredModels
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** The Downloaded models row's summary: their storage, and how much of it nothing in this build needs. */
@Composable
internal fun storedModelsSummary(models: StoredModels?): String {
    if (models == null) return stringResource(MR.strings.model_artifacts_summary)
    val total = formatModelArtifactSize(models.totalBytes)
    return if (models.obsoleteBytes > 0) {
        stringResource(MR.strings.model_artifacts_storage_summary, total, formatModelArtifactSize(models.obsoleteBytes))
    } else {
        total
    }
}

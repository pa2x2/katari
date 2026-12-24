package eu.kanade.tachiyomi.ui.entry.missingsource

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.katari.entry.ui.extension.ExtensionTrustDialog
import eu.kanade.presentation.entry.components.MissingSourceSheet
import eu.kanade.tachiyomi.extension.missing.MissingSourceCause

/** Shows [model]'s sheet for the source [sourceName]; [onAddStore] opens the extension stores, [onMigrate]
 * moves the entry to another source. */
@Composable
fun EntryMissingSourceSheet(
    model: MissingSourceViewModel,
    sourceName: String,
    onAddStore: () -> Unit,
    onMigrate: (() -> Unit)?,
) {
    val shown by model.sheetShown.collectAsStateWithLifecycle()
    if (!shown) return
    // Collected only while shown, so the store listings are looked up only for an open sheet
    val cause by model.cause.collectAsStateWithLifecycle()
    val listing by model.listing.collectAsStateWithLifecycle()
    val installStep by model.installStep.collectAsStateWithLifecycle()
    var trusting by rememberSaveable { mutableStateOf(false) }
    val shownCause = cause ?: return
    MissingSourceSheet(
        sourceName = sourceName,
        cause = shownCause,
        listing = listing,
        installStep = installStep,
        onInstall = model::install,
        onTrust = { trusting = true },
        onAddStore = onAddStore,
        onMigrate = onMigrate,
        onDismissRequest = model::dismissSheet,
    )
    if (trusting && shownCause is MissingSourceCause.NotLoaded) {
        ExtensionTrustDialog(
            extension = shownCause.extension,
            onTrust = { model.trust(shownCause.extension) },
            onDismissRequest = { trusting = false },
        )
    }
}

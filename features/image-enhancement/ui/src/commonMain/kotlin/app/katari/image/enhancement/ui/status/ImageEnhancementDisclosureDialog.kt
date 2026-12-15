package app.katari.image.enhancement.ui.status

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import app.katari.presentation.kit.dialog.ConfirmDialog
import kotlinx.coroutines.launch

/** Asks before images first go to a server, whenever enhancing waits for that answer in [holds]. */
@Composable
fun ImageEnhancementDisclosureDialog(holds: ImageEnhancementHolds) {
    val asking by holds.asking.collectAsState(null)
    val scope = rememberCoroutineScope()
    val disclosure = asking ?: return
    ConfirmDialog(
        title = disclosure.title,
        text = disclosure.message,
        confirmLabel = disclosure.confirmationLabel,
        onConfirm = { scope.launch { holds.allow(disclosure) } },
        onDismissRequest = { holds.decline(disclosure) },
    )
}

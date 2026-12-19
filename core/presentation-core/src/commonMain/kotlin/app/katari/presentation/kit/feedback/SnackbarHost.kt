package app.katari.presentation.kit.feedback

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDefaults
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Close
import app.katari.presentation.kit.mascot.Pon
import app.katari.presentation.kit.theme.KatariTheme
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Material's own `Snackbar(snackbarData)` with a Material Symbols close button that indefinite snackbars always get, so
 * it has to restate that overload's margin and action color, which the slot-based `Snackbar` leaves out. A
 * [MascotSnackbarVisuals] opens its message with Pon's face. Every snackbar can be swiped away sideways, which
 * dismisses it as its close button would.
 */
@Composable
fun SnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val closeLabel = stringResource(MR.strings.action_close)

    androidx.compose.material3.SnackbarHost(
        hostState = hostState,
        modifier = modifier,
    ) { snackbarData ->
        // Keyed so the next snackbar starts in place rather than where the swiped one was left.
        key(snackbarData) {
            SwipeToDismissBox(
                state = rememberSwipeToDismissBoxState(),
                backgroundContent = {},
                onDismiss = { snackbarData.dismiss() },
            ) {
                KitSnackbar(snackbarData, closeLabel)
            }
        }
    }
}

@Composable
private fun KitSnackbar(snackbarData: SnackbarData, closeLabel: String) {
    Snackbar(
        modifier = Modifier.padding(KatariTheme.spacing.m),
        shape = KatariTheme.shapes.medium,
        action = snackbarData.visuals.actionLabel?.let { actionLabel ->
            {
                TextButton(
                    onClick = snackbarData::performAction,
                    colors = ButtonDefaults.textButtonColors(contentColor = SnackbarDefaults.actionColor),
                ) {
                    Text(text = actionLabel)
                }
            }
        },
        dismissAction = if (
            snackbarData.visuals.withDismissAction ||
            snackbarData.visuals.duration == SnackbarDuration.Indefinite
        ) {
            {
                IconButton(onClick = snackbarData::dismiss) {
                    Icon(
                        imageVector = MaterialSymbols.Rounded.Close,
                        contentDescription = closeLabel,
                    )
                }
            }
        } else {
            null
        },
    ) {
        val mascot = (snackbarData.visuals as? MascotSnackbarVisuals)?.mascot
        if (mascot != null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Pon(mascot)
                Text(text = snackbarData.visuals.message)
            }
        } else {
            Text(text = snackbarData.visuals.message)
        }
    }
}

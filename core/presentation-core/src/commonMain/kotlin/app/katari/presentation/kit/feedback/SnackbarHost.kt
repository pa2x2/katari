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
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Close
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.focus.rememberControlInteractions
import app.katari.presentation.kit.mascot.Pon
import app.katari.presentation.kit.shortcut.KeyboardShortcutHandler
import app.katari.presentation.kit.shortcut.ScreenShortcuts
import app.katari.presentation.kit.theme.KatariTheme
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * A scaffold's snackbars; one opened with `MascotSnackbarVisuals` shows Pon's face, for a result worth one, such as a
 * finished library update. Each is Material's own `Snackbar(snackbarData)` with a Material Symbols close button that
 * indefinite snackbars always get, so it has to restate that overload's margin and action color, which the slot-based
 * `Snackbar` leaves out. Every snackbar can be swiped away sideways, which dismisses it as its close button would, and
 * Enter picks its action.
 */
@Composable
fun SnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val closeLabel = stringResource(MR.strings.action_close)

    androidx.compose.material3.SnackbarHost(
        hostState = hostState.material,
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
                KeyboardShortcutHandler(ScreenShortcuts.takeOffer(actionLabel), onTrigger = snackbarData::performAction)
                TextButton(
                    onClick = snackbarData::performAction,
                    interactionSource = rememberControlInteractions(),
                    colors = ButtonDefaults.textButtonColors(contentColor = SnackbarDefaults.actionColor),
                ) {
                    Text(text = actionLabel)
                }
            }
        },
        dismissAction = if (
            snackbarData.visuals.withDismissAction ||
            snackbarData.visuals.duration == SnackbarDuration.Indefinite.material
        ) {
            {
                IconButton(
                    onClick = snackbarData::dismiss,
                    interactionSource = rememberControlInteractions(),
                ) {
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
        val mascot = (snackbarData.visuals as? KitSnackbarVisuals)?.mascot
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

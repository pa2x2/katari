package app.katari.presentation.kit.field

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.TimePickerLayoutType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.katari.presentation.kit.dialog.Dialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.theme.KatariTheme
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** The time a time picker is on. */
@Stable
class TimePickerState internal constructor(internal val material: androidx.compose.material3.TimePickerState) {
    val hour: Int get() = material.hour
    val minute: Int get() = material.minute
}

/**
 * The state of a [TimePicker] that starts at [initialHour], from 0 to 23, and [initialMinute], on a 24-hour clock or
 * one with AM and PM.
 */
@Composable
fun rememberTimePickerState(initialHour: Int, initialMinute: Int, is24Hour: Boolean): TimePickerState {
    val state = androidx.compose.material3.rememberTimePickerState(
        initialHour = initialHour,
        initialMinute = initialMinute,
        is24Hour = is24Hour,
    )
    return remember(state) { TimePickerState(state) }
}

/** A clock to pick a time on, with its hour and minute as fields above it, or beside it in a window that is wide. */
@Composable
fun TimePicker(state: TimePickerState, modifier: Modifier = Modifier) {
    val colors = KatariTheme.colors
    val layout = TimePickerDefaults.layoutType()
    FittingPicker(if (layout == TimePickerLayoutType.Vertical) ClockWidth else ClockBesideFieldsWidth, modifier) {
        androidx.compose.material3.TimePicker(
            state = state.material,
            colors = TimePickerDefaults.colors(
                clockDialSelectedContentColor = colors.onSecondary,
                selectorColor = colors.secondary,
                periodSelectorSelectedContainerColor = colors.selected,
                periodSelectorSelectedContentColor = colors.onSecondaryContainer,
                timeSelectorSelectedContainerColor = colors.selected,
                timeSelectorSelectedContentColor = colors.onSecondaryContainer,
            ),
            layoutType = layout,
        )
    }
}

/** A clock in its own dialog. [dismiss] defaults to Cancel; a later step of a picker can make it go back instead. */
@Composable
fun TimePickerDialog(
    title: String,
    state: TimePickerState,
    confirm: DialogAction,
    onDismissRequest: () -> Unit,
    dismiss: DialogAction = DialogAction(stringResource(MR.strings.action_cancel), onDismissRequest),
) {
    Dialog(onDismissRequest = onDismissRequest, title = title, confirm = confirm, dismiss = dismiss) {
        TimePicker(state = state, modifier = Modifier.fillMaxWidth())
    }
}

// What Material's clock and fields take with their am and pm, one above the other and side by side
private val ClockWidth = 280.dp
private val ClockBesideFieldsWidth = 512.dp

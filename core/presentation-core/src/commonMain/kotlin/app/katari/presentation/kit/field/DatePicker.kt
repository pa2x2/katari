package app.katari.presentation.kit.field

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.katari.presentation.kit.content.ProvideTextRole
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.dialog.Dialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.pointer.touchMargin
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.LocalContentColor
import app.katari.presentation.kit.theme.TextRole
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** The day a date picker is on. Days are UTC midnight epoch milliseconds. */
@Stable
class DatePickerState internal constructor(internal val material: androidx.compose.material3.DatePickerState) {
    val selectedDateMillis: Long? get() = material.selectedDateMillis
}

/** [isSelectable] tells which days, as UTC midnight epoch milliseconds, can be picked. */
@Composable
fun rememberDatePickerState(
    initialSelectedDateMillis: Long? = null,
    isSelectable: (Long) -> Boolean = { true },
): DatePickerState {
    val state = androidx.compose.material3.rememberDatePickerState(
        initialSelectedDateMillis = initialSelectedDateMillis,
        selectableDates = remember(isSelectable) {
            object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = isSelectable(utcTimeMillis)
            }
        },
    )
    return remember(state) { DatePickerState(state) }
}

/** A calendar to pick a day from, for a dialog or panel that has its own title. */
@Composable
fun DatePicker(state: DatePickerState, modifier: Modifier = Modifier) {
    val colors = KatariTheme.colors
    FittingPicker(CalendarWidth, modifier) {
        androidx.compose.material3.DatePicker(
            state = state.material,
            title = null,
            headline = null,
            showModeToggle = false,
            colors = DatePickerDefaults.colors(
                containerColor = Color.Transparent,
                selectedDayContainerColor = colors.selected,
                selectedDayContentColor = colors.onSecondaryContainer,
                selectedYearContainerColor = colors.selected,
                selectedYearContentColor = colors.onSecondaryContainer,
            ),
        )
    }
}

/**
 * A calendar in its own dialog, under the day picked so far; [confirmLabel] names what picking the date does, and
 * stays disabled until one is.
 */
@Composable
fun DatePickerDialog(
    title: String,
    state: DatePickerState,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        title = title,
        confirm = DialogAction(confirmLabel, onConfirm, enabled = state.selectedDateMillis != null),
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onDismissRequest),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s)) {
            PickedDate(state)
            // The days keep their own margin, so the calendar reaches into the dialog's on both sides
            DatePicker(state, Modifier.fillMaxWidth().touchMargin(KatariTheme.spacing.m, KatariTheme.sizes.none))
        }
    }
}

@Composable
private fun PickedDate(state: DatePickerState) {
    if (state.selectedDateMillis == null) {
        Text(stringResource(MR.strings.no_date_picked), role = TextRole.DetailTitle)
    } else {
        ProvideTextRole(TextRole.DetailTitle) {
            DatePickerDefaults.DatePickerHeadline(
                selectedDateMillis = state.selectedDateMillis,
                displayMode = state.material.displayMode,
                dateFormatter = remember { DatePickerDefaults.dateFormatter() },
                contentColor = LocalContentColor.current,
            )
        }
    }
}

// The least Material lays its calendar out in
private val CalendarWidth = 360.dp

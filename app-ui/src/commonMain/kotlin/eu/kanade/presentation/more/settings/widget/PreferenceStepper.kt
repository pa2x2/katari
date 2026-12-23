package eu.kanade.presentation.more.settings.widget

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.control.Stepper
import eu.kanade.presentation.more.settings.Preference
import kotlinx.coroutines.launch
import tachiyomi.presentation.core.util.collectAsState

/** The stepper of [item] on its own, for its row and for anything that shows it apart from the row. */
@Composable
fun PreferenceStepper(item: Preference.PreferenceItem.StepperPreference, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val value by item.preference.collectAsState()
    Stepper(
        value = value,
        valueRange = item.valueRange,
        step = item.step,
        kind = item.kind,
        valueFormatter = item.valueFormatter,
        inputSuffix = item.inputSuffix,
        decreaseContentDescription = item.decreaseContentDescription,
        increaseContentDescription = item.increaseContentDescription,
        editContentDescription = item.editContentDescription,
        onValueChange = { target ->
            scope.launch {
                if (item.onValueChanged(target)) item.preference.set(target)
            }
        },
        modifier = modifier.then(item.stepperModifier),
    )
}

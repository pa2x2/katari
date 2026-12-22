package app.katari.presentation.kit.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.control.Stepper
import app.katari.presentation.kit.control.StepperInput
import app.katari.presentation.kit.control.StepperKind
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import tachiyomi.core.common.preference.Preference

/**
 * A number set a step at a time, such as a text size, with the value typed in where the stepper's field allows. [kind]
 * says what it adjusts, which picks A− and A+ or − and +, and [input] how the value is typed. [subtitle] says more
 * about it, such as how long a value lasts. [presets] are chips of the values most often picked, under the title and
 * stepper, such as the usual playback speeds, so they and the stepper read as one setting. [setting] is the setting it
 * sets, whose mark the app shows after the title ([SettingMarks]).
 */
@Composable
fun StepperRow(
    title: String,
    value: Int,
    valueRange: IntRange,
    step: Int,
    kind: StepperKind,
    valueFormatter: (Int) -> String,
    inputSuffix: String,
    decreaseContentDescription: String,
    increaseContentDescription: String,
    editContentDescription: String,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    input: StepperInput = StepperInput.WholeNumber,
    subtitle: String? = null,
    presets: (@Composable FlowRowScope.() -> Unit)? = null,
    setting: Preference<*>? = null,
) {
    val density = LocalRowDensity.current
    val mark = rememberRowSettingMark(setting, title, density.titleRole, suffix = null)
    Box(
        modifier = modifier
            .then(mark.rowModifier)
            .fillMaxWidth()
            .padding(horizontal = LocalRowInset.current, vertical = density.verticalPadding),
    ) {
        TrailingControlsLayout(
            leading = {},
            words = {
                // A stepper leaves the title little room, so the reset follows the title's marks rather than the
                // row's end
                RowTitle(
                    title,
                    mark.reset?.let { reset ->
                        {
                            mark.titleSuffix?.invoke()
                            reset()
                        }
                    } ?: mark.titleSuffix,
                )
            },
            trailing = {
                Stepper(
                    value = value,
                    valueRange = valueRange,
                    step = step,
                    kind = kind,
                    valueFormatter = valueFormatter,
                    inputSuffix = inputSuffix,
                    decreaseContentDescription = decreaseContentDescription,
                    increaseContentDescription = increaseContentDescription,
                    editContentDescription = editContentDescription,
                    onValueChange = onValueChange,
                    input = input,
                )
            },
            leadingGap = KatariTheme.sizes.none,
            trailingGap = KatariTheme.spacing.l,
            // Under the stepper too, so the explanation and the presets don't squeeze into the title's narrow room
            below = {
                if (subtitle != null || presets != null) {
                    Column(
                        modifier = Modifier.padding(top = KatariTheme.spacing.xs),
                        verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
                    ) {
                        subtitle?.let { Text(it, role = TextRole.Supporting) }
                        presets?.let {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s), content = it)
                        }
                    }
                }
            },
            belowUnderTrailing = true,
        )
    }
}

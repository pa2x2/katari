package app.katari.desktop.display.size

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import app.katari.presentation.kit.control.StepperKind
import dev.zacsweers.metro.Inject
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.appearance.InterfaceSizeSetting
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** The interface size the window draws at on top of the session's scale, which its shortcuts change too. */
@Inject
class DesktopInterfaceSizeSetting(
    private val preferences: InterfaceSizePreferences,
    private val panel: InterfaceSizePanel,
) : InterfaceSizeSetting {
    @Composable
    override fun preferenceItem(): Preference.PreferenceItem<out Any, out Any> {
        val density = LocalDensity.current
        val pointer = remember(density) { StepperPointer(density) }
        val item = Preference.PreferenceItem.StepperPreference(
            preference = preferences.interfaceSize,
            valueRange = InterfaceSize.RANGE,
            step = InterfaceSize.STEP,
            kind = StepperKind.TextSize,
            valueFormatter = { "$it%" },
            inputSuffix = "%",
            decreaseContentDescription = stringResource(MR.strings.keyboard_shortcut_interface_smaller),
            increaseContentDescription = stringResource(MR.strings.keyboard_shortcut_interface_larger),
            editContentDescription = stringResource(MR.strings.action_edit_interface_size),
            title = stringResource(MR.strings.pref_interface_size),
            subtitle = stringResource(MR.strings.pref_interface_size_summary),
        )
        return item.copy(
            stepperModifier = Modifier.tracksStepper(pointer),
            onValueChanged = {
                panel.openUnder(pointer, item)
                true
            },
        )
    }
}

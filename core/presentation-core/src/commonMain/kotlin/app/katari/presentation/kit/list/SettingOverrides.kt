package app.katari.presentation.kit.list

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.RestartAlt
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import kotlinx.coroutines.launch
import tachiyomi.core.common.preference.Preference
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Settings that what is open keeps values of its own for, over the person's own, such as a comic's reading mode in a
 * reader's settings. A row given a setting overridden here ([SettingsRow], [ToggleRow], [SliderRow], [StepperRow],
 * [ChipsRow]) shows a dot after its title and, at its end, a button that puts back the person's own value, or what the
 * source of what is open suggests in its place.
 */
interface SettingOverrides {
    /** Whether [setting] has a value of its own here; read while composing, so a row follows it. */
    @Composable
    fun isOverridden(setting: Preference<*>): Boolean

    /** Drops the value of its own [setting] has here, so the person's own or the source's suggestion applies again. */
    suspend fun reset(setting: Preference<*>)

    /** Whether resetting [setting] here returns to what the source suggests rather than the person's own value. */
    @Composable
    fun resetsToSuggestion(setting: Preference<*>): Boolean = false
}

/** The [SettingOverrides] a [app.katari.presentation.kit.sheet.ViewerSettingsPanel] gives its rows; null elsewhere. */
internal val LocalSettingOverrides = staticCompositionLocalOf<SettingOverrides?> { null }

/** The dot after the title of a row whose setting is overridden. */
@Composable
internal fun OverriddenDot() {
    val description = stringResource(MR.strings.setting_overridden)
    Box(
        modifier = Modifier
            .size(KatariTheme.spacing.s)
            .clip(KatariTheme.shapes.full)
            .background(KatariTheme.colors.primary)
            .semantics { contentDescription = description },
    )
}

/**
 * The button at the end of a row whose [setting] is overridden in [overrides], which drops that value. It takes only
 * its icon's room in the row, its touch area reaching into the row's padding and gaps, so a row doesn't grow or wrap
 * its title when its value changes and move what is under it.
 */
@Composable
internal fun OverrideResetButton(overrides: SettingOverrides, setting: Preference<*>) {
    val scope = rememberCoroutineScope()
    val iconSize = KatariTheme.sizes.icon
    // Around the button rather than on it, since the button keeps its minimum touch size outside its own modifier
    Box(
        modifier = Modifier.layout { measurable, constraints ->
            val button = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
            val size = iconSize.roundToPx()
            layout(size, size) { button.place((size - button.width) / 2, (size - button.height) / 2) }
        },
    ) {
        IconButton(
            icon = MaterialSymbols.Rounded.RestartAlt,
            contentDescription = stringResource(
                if (overrides.resetsToSuggestion(setting)) {
                    MR.strings.setting_override_reset_suggestion
                } else {
                    MR.strings.setting_override_reset
                },
            ),
            onClick = { scope.launch { overrides.reset(setting) } },
            tone = ContentTone.Secondary,
        )
    }
}

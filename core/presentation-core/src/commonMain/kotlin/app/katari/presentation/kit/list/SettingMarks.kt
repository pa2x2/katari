package app.katari.presentation.kit.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.selection.secondaryClick
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import tachiyomi.core.common.preference.Preference

/**
 * What the app shows after the title of a row that edits a setting, such as whether the setting syncs. Rows given the
 * setting they edit ([SettingsRow], [ToggleRow], [SliderRow], [StepperRow], [ChipsRow], [ControlRow],
 * [ThemeChoiceRow]) draw it on their title's line, as do the headers of groups, sheets, drawers and app bars given one,
 * in Settings and wherever else a setting is changed; where the app provides none, they show their title alone.
 * A mark opens what it stands for, such as the setting's sync choice; a right-click anywhere on the row opens it too.
 */
interface SettingMarks {
    /** Whether [setting] has a mark at all, so a row without one leaves its right-click alone. */
    fun hasMark(setting: Preference<*>): Boolean

    /**
     * The mark of [setting], whose row is titled [title] in [role]'s text, and what it opens while [open]. The row
     * keeps [open], so a right-click on it opens the same thing.
     */
    @Composable
    fun Mark(setting: Preference<*>, title: String, role: TextRole, open: Boolean, onOpenChange: (Boolean) -> Unit)

    /**
     * [Mark] for a choice made for one title: the title's own value of [setting], or one that stands in for no setting,
     * such as the dub, where it is null.
     */
    @Composable
    fun TitleChoiceMark(
        setting: Preference<*>?,
        title: String,
        role: TextRole,
        open: Boolean,
        onOpenChange: (Boolean) -> Unit,
    )
}

/** The app's [SettingMarks]; null where it gives none. */
val LocalSettingMarks = staticCompositionLocalOf<SettingMarks?> { null }

/**
 * The mark of a choice made for the title that is open rather than for every title, such as whether a series' subtitle
 * look syncs, for the title suffix of the row, sheet or panel named [title] that makes it, in [role]'s text. [setting] is the setting the
 * title's value stands in for, such as the default subtitle look; null for a choice with none, such as the dub. A row
 * whose setting a [SettingOverrides] overrides shows this mark by itself. It draws nothing where the app gives no marks.
 */
@Composable
fun TitleChoiceMark(
    title: String,
    role: TextRole = LocalRowDensity.current.titleRole,
    setting: Preference<*>? = null,
) {
    val marks = LocalSettingMarks.current ?: return
    var open by rememberSaveable { mutableStateOf(false) }
    marks.TitleChoiceMark(setting, title, role, open) { open = it }
}

/**
 * A row's mark: what follows its title, the right-click on the row that opens what the mark opens, and, while its
 * setting is overridden in [LocalSettingOverrides], the button at the row's end that drops that value.
 */
internal class RowSettingMark(
    val titleSuffix: (@Composable () -> Unit)?,
    val rowModifier: Modifier,
    val reset: (@Composable () -> Unit)?,
)

/** [title] with its row's [mark] after it, and at its end the button that drops an overriding value. */
@Composable
internal fun MarkedTitleLine(title: String, mark: RowSettingMark, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.weight(1f)) { RowTitle(title, mark.titleSuffix) }
        mark.reset?.invoke()
    }
}

/**
 * [suffix] followed by [setting]'s marks, for a title in [role]'s text: the dot of a value of its own here, then the
 * app's mark with the right-click that opens it.
 */
@Composable
internal fun rememberRowSettingMark(
    setting: Preference<*>?,
    title: String,
    role: TextRole,
    suffix: (@Composable () -> Unit)?,
): RowSettingMark {
    val marks = LocalSettingMarks.current?.takeIf { setting != null && it.hasMark(setting) }
    val overrides = LocalSettingOverrides.current
    var open by rememberSaveable { mutableStateOf(false) }
    val overridden = setting != null && overrides != null && overrides.isOverridden(setting)
    if (setting == null || (marks == null && !overridden)) return RowSettingMark(suffix, Modifier, reset = null)
    return RowSettingMark(
        titleSuffix = {
            suffix?.invoke()
            if (overridden) OverriddenDot()
            if (overridden) {
                marks?.TitleChoiceMark(setting, title, role, open) { open = it }
            } else {
                marks?.Mark(setting, title, role, open) { open = it }
            }
        },
        rowModifier = if (marks != null) Modifier.secondaryClick(enabled = true) { open = true } else Modifier,
        reset = overrides?.takeIf { overridden }?.let { { OverrideResetButton(it, setting) } },
    )
}

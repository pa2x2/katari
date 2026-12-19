package eu.kanade.presentation.more.settings.screen.browse.longpress

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.core.common.CustomPreferences
import app.katari.presentation.kit.list.ReorderHandle
import app.katari.presentation.kit.list.ReorderPosition
import app.katari.presentation.kit.list.RowGroupNote
import app.katari.presentation.kit.list.SettingsRow
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * One long-press action in a priority list. With [position] it can be moved: [handleModifier] makes its grip drag it,
 * and [modifier] carries the row's drag handling.
 */
@Composable
internal fun LongPressActionRow(
    action: CustomPreferences.BrowseLongPressAction,
    supportingText: String,
    modifier: Modifier = Modifier,
    handleModifier: Modifier = Modifier,
    position: ReorderPosition? = null,
) {
    SettingsRow(
        title = stringResource(action.titleRes),
        modifier = modifier,
        subtitle = supportingText,
        trailing = position?.let {
            { ReorderHandle(handleModifier, position = it) }
        },
    )
}

@Composable
internal fun LongPressActionsExplanation() {
    RowGroupNote(stringResource(MR.strings.pref_browse_long_press_action_priority_summary))
}

@Composable
internal fun defaultActionSupportingText(action: CustomPreferences.BrowseLongPressAction): String {
    return when (action) {
        CustomPreferences.BrowseLongPressAction.LIBRARY_ACTION ->
            stringResource(MR.strings.pref_browse_long_press_action_library_available)
        CustomPreferences.BrowseLongPressAction.PREVIEW ->
            stringResource(MR.strings.pref_browse_long_press_action_preview_available)
        CustomPreferences.BrowseLongPressAction.IMMERSIVE ->
            stringResource(MR.strings.pref_browse_long_press_action_immersive_support_info)
        CustomPreferences.BrowseLongPressAction.OPEN_SERIES ->
            stringResource(MR.strings.pref_browse_long_press_action_open_series_available)
    }
}

@Composable
internal fun sourceActionSupportingText(
    action: CustomPreferences.BrowseLongPressAction,
    immersiveAvailable: Boolean,
): String {
    return when (action) {
        CustomPreferences.BrowseLongPressAction.LIBRARY_ACTION ->
            stringResource(MR.strings.pref_browse_long_press_action_library_available)
        CustomPreferences.BrowseLongPressAction.PREVIEW ->
            stringResource(MR.strings.pref_browse_long_press_action_preview_available)
        CustomPreferences.BrowseLongPressAction.IMMERSIVE -> stringResource(
            if (immersiveAvailable) {
                MR.strings.pref_browse_long_press_action_immersive_supported
            } else {
                MR.strings.pref_browse_long_press_action_immersive_unsupported
            },
        )
        CustomPreferences.BrowseLongPressAction.OPEN_SERIES ->
            stringResource(MR.strings.pref_browse_long_press_action_open_series_available)
    }
}

internal fun actionKey(action: CustomPreferences.BrowseLongPressAction): String {
    return "action:${action.name}"
}

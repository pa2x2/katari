package app.katari.sync.ui.arrival.change.named

import app.katari.entry.viewer.settings.tools.ViewerToolLayout
import app.katari.entry.viewer.settings.tools.ViewerToolPlace
import app.katari.sync.ui.arrival.change.switchChange
import dev.icerock.moko.resources.StringResource
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Where a viewer shows its tools, named "[viewer] tools": for each place, the tools it gained and lost or that only
 * their order changed ("Top bar: Added Search"), and whether the bottom row names them. Each tool is named by [title].
 */
internal fun <T : Any> toolLayoutSetting(
    viewer: StringResource,
    preference: (PreferenceStore) -> Preference<ViewerToolLayout<T>>,
    title: (T) -> StringResource,
): NamedSetting = namedSetting(
    { stringResource(MR.strings.sync_setting_viewer_tools, stringResource(viewer)) },
    preference,
) { _, value, _ ->
    ViewerToolPlace.entries.flatMap { place ->
        orderChanges(stringResource(place.title), value.before.tools(place), value.after.tools(place)) {
            stringResource(title(it))
        }
    } + listOfNotNull(
        switchChange(
            stringResource(MR.strings.viewer_tools_show_names),
            value.before.showsNames,
            value.after.showsNames,
        ),
    )
}

private val ViewerToolPlace.title: StringResource
    get() = when (this) {
        ViewerToolPlace.TopBar -> MR.strings.viewer_tools_top_bar
        ViewerToolPlace.BottomRow -> MR.strings.viewer_tools_bottom_row
        ViewerToolPlace.Menu -> MR.strings.viewer_tools_in_menu
        ViewerToolPlace.NotShown -> MR.strings.viewer_tools_not_shown
    }

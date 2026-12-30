package eu.kanade.presentation.more.settings

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import app.katari.presentation.kit.navigation.AppBarTitle
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.more.settings.widget.ProfileSpecificChip
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun PreferenceScaffold(
    titleRes: StringResource,
    isProfileSpecific: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
    onBackPressed: (() -> Unit)? = null,
    itemsProvider: @Composable () -> List<Preference>,
) {
    SettingsPageScaffold(
        titleContent = {
            AppBarTitle(
                title = stringResource(titleRes),
                titleSuffix = if (isProfileSpecific) {
                    { ProfileSpecificChip() }
                } else {
                    null
                },
            )
        },
        navigateUp = onBackPressed,
        actions = actions,
    ) { contentPadding ->
        PreferenceScreen(
            items = itemsProvider(),
            contentPadding = contentPadding,
        )
    }
}

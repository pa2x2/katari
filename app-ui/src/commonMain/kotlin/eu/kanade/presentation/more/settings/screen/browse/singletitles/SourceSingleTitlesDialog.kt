package eu.kanade.presentation.more.settings.screen.browse.singletitles

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import app.katari.core.common.SingleTitleOpening
import app.katari.presentation.kit.dialog.ChoiceDialog
import app.katari.presentation.kit.list.ChoiceRow
import app.katari.ui.di.LocalAppUiGraph
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/** Asks what tapping a single title of one source opens, or whether it follows the profile's choice. */
@Composable
fun SourceSingleTitlesDialog(
    sourceId: Long,
    sourceName: String,
    onDismissRequest: () -> Unit,
) {
    val graph = LocalAppUiGraph.current
    val customPreferences = remember { graph.customPreferences }
    val default by customPreferences.singleTitleOpening.collectAsState()
    val overrides by customPreferences.singleTitleOpeningOverrides.collectAsState()
    val label = @Composable { opening: SingleTitleOpening? ->
        stringResource(opening?.labelRes ?: MR.strings.pref_browse_long_press_action_use_profile_default)
    }
    val labels = listOf(null, SingleTitleOpening.CONTENT, SingleTitleOpening.DETAILS).associateWith { label(it) }
    ChoiceDialog(
        title = stringResource(MR.strings.single_titles),
        options = labels.keys.toList(),
        optionLabel = labels::getValue,
        onDismissRequest = onDismissRequest,
        text = sourceName,
    ) { opening ->
        ChoiceRow(
            title = labels.getValue(opening),
            subtitle = stringResource(default.labelRes).takeIf { opening == null },
            selected = overrides[sourceId] == opening,
            onClick = {
                customPreferences.setSingleTitleOpeningOverride(sourceId, opening)
                onDismissRequest()
            },
        )
    }
}

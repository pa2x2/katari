package app.katari.sync.ui.arrival

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.katari.presentation.kit.feedback.LocalAppMessages
import app.katari.presentation.kit.feedback.MessageAction
import app.katari.sync.client.arrival.ArrivedSetting
import app.katari.sync.ui.SyncUiGraph
import app.katari.sync.ui.arrival.change.ChangeLookups
import app.katari.sync.ui.arrival.change.itemsText
import app.katari.sync.ui.arrival.change.line
import app.katari.sync.ui.choice.settingRows
import app.katari.ui.di.LocalAppUiGraph
import dev.zacsweers.metrox.viewmodel.metroViewModel
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Tells the settings each sync changes here from other devices while the app is open, once, as a message on the screen
 * the person is on, with Review opening those changes in a sheet ([ArrivalSheet]), whose See all changes opens
 * Sync → Changed on other devices ([onOpenAll]).
 */
@Composable
fun SettingArrivalNotices(onOpenAll: () -> Unit, graph: SyncUiGraph = LocalAppUiGraph.current) {
    val messages = LocalAppMessages.current
    val model = metroViewModel<ArrivedSettingsViewModel>()
    var arrived by remember { mutableStateOf<List<ArrivedSetting>?>(null) }
    // The told changes rather than their sync: a later sync that changes one again takes it into its own batch
    var reviewing by rememberSaveable { mutableStateOf<LongArray?>(null) }
    LaunchedEffect(graph) { graph.settingArrivals.arrivals().collect { if (it.isNotEmpty()) arrived = it } }
    reviewing?.let { ids ->
        ArrivalSheet(
            ids = ids.toSet(),
            model = model,
            onDismissRequest = { reviewing = null },
            onSeeAll = {
                reviewing = null
                onOpenAll()
            },
            graph = graph,
        )
    }
    val told = arrived ?: return
    val text = arrivalText(told, graph.changeLookups)
    val review = stringResource(MR.strings.sync_arrived_review)
    LaunchedEffect(told) {
        if (text != null) {
            val ids = told.map { it.id }.toLongArray()
            messages.show(text, long = true, action = MessageAction(review) { reviewing = ids })
        }
        arrived = null
    }
}

/**
 * What one sync changed and the device it came from: what happened when it is one setting or menu and that fits in one
 * part ("From expertbook: Hid MangaDex and Comick"), else the names of the parts that changed, else how many settings.
 * Null when every setting reads as it did before ([arrivedRows]).
 */
@Composable
private fun arrivalText(arrived: List<ArrivedSetting>, lookups: ChangeLookups): String? {
    val settingRows = settingRows()
    val rows = arrivedRows(arrived, settingRows, lookups).ifEmpty { return null }
    val device = rows.fromName()
    val first = rows.first().newest
    val single = rows.singleOrNull()
    val parts = single?.parts.orEmpty()
    val part = parts.singleOrNull()?.takeIf { it.full == it.text }
    val name = when {
        parts.isNotEmpty() -> itemsText(parts.map { it.name }.distinct())
        single != null -> first.name(settingRows, lookups)
        else -> null
    }
    val area = first.areaTitle().takeIf { single != null }
    return when {
        part != null -> stringResource(MR.strings.sync_arrived_change_from, device, parts.line(rowTitle = null))
        name != null -> stringResource(MR.strings.sync_arrived_named, name, device)
        area != null -> stringResource(MR.strings.sync_arrived_area, area, device)
        else -> rows.settingCount().let { pluralStringResource(MR.plurals.sync_arrived_settings, it, it, device) }
    }
}

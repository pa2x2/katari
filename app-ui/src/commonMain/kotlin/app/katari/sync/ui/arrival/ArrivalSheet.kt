package app.katari.sync.ui.arrival

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.list.RowGroupAction
import app.katari.presentation.kit.list.rowGroupItems
import app.katari.presentation.kit.sheet.Sheet
import app.katari.presentation.kit.sheet.SheetActions
import app.katari.presentation.kit.sheet.SheetHeader
import app.katari.sync.client.arrival.KeepMine
import app.katari.sync.ui.SyncUiGraph
import app.katari.sync.ui.choice.settingRows
import app.katari.ui.di.LocalAppUiGraph
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The settings a message told changed here ([ids]), opened from that message: each says what changed and offers Keep
 * mine, and Keep all mine keeps every one still offered. What it shows counts as seen.
 */
@Composable
internal fun ArrivalSheet(
    ids: Set<Long>,
    model: ArrivedSettingsViewModel,
    onDismissRequest: () -> Unit,
    onSeeAll: () -> Unit,
    graph: SyncUiGraph = LocalAppUiGraph.current,
) {
    val lookups = graph.changeLookups
    val changes by model.changes.collectAsState()
    val told = changes?.filter { it.id in ids }
    LaunchedEffect(told) { told?.let(model::markSeen) }
    val settingRows = settingRows()
    val rows = told?.let { arrivedRows(it, settingRows, lookups) }
    // Nothing told is left to show: changed here since, changed back by another device, or gone after 14 days
    if (rows?.isEmpty() == true) {
        LaunchedEffect(Unit) { onDismissRequest() }
        return
    }
    Sheet(onDismissRequest = onDismissRequest, capHeight = true) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (rows != null) {
                val count = rows.settingCount()
                SheetHeader(
                    title = pluralStringResource(MR.plurals.sync_arrived_settings, count, count, rows.fromName()),
                )
            }
            // Settings of several profiles say whose each is
            val shown = rows.orEmpty()
            val profileNamed = shown.mapNotNull { it.newest.profileId }.distinct().size > 1
            RowList(modifier = Modifier.fillMaxWidth().weight(1f, fill = false)) {
                rowGroupItems(shown, key = { it.newest.id }) { row ->
                    val profile = row.newest.profileId?.takeIf { profileNamed }?.let(lookups::profile)
                    ArrivedRowContent(row, row.title(settingRows, lookups), profile, model::keepMine)
                }
                // With one left, Keep all mine is that row's Keep mine. It keeps only what the sheet shows, never a change
                // left out of it, such as a setting this platform doesn't offer.
                val offered = shown.filter { it.keepMine == KeepMine.OFFERED }
                if (offered.size > 1) {
                    item(key = "keep-all") {
                        var choosing by remember { mutableStateOf(false) }
                        RowGroupAction(
                            label = stringResource(MR.strings.sync_keep_all_mine),
                            onClick = { choosing = true },
                            menu = {
                                KeepMineMenu(choosing, { choosing = false }, count = offered.settingCount()) {
                                    model.keepMine(offered.flatMap { row -> row.settings }, it)
                                }
                            },
                        )
                    }
                }
            }
            SheetActions(
                confirm = DialogAction(stringResource(MR.strings.sync_arrived_see_all), onSeeAll),
                dismiss = DialogAction(stringResource(MR.strings.action_close), onDismissRequest),
            )
        }
    }
}

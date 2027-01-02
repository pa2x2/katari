package eu.kanade.presentation.more.stats.layout

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.control.SegmentedButtons
import app.katari.presentation.kit.control.Switch
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.list.ReorderHandle
import app.katari.presentation.kit.list.ReorderPosition
import app.katari.presentation.kit.list.ReorderableRowGroupItem
import app.katari.presentation.kit.list.RowGroupHeader
import app.katari.presentation.kit.list.RowGroupItem
import app.katari.presentation.kit.list.RowGroupPosition
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.list.dragsWithMouse
import app.katari.presentation.kit.sheet.Sheet
import app.katari.presentation.kit.sheet.SheetActions
import app.katari.presentation.kit.sheet.SheetHeader
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.sync.client.part.DataGroup
import app.katari.sync.ui.choice.DataSyncMark
import app.katari.ui.di.LocalAppUiGraph
import eu.kanade.presentation.components.GuideButton
import eu.kanade.presentation.more.stats.components.rememberStatisticsDurationFormatter
import eu.kanade.presentation.more.stats.data.StatsRecapNotifications
import sh.calvin.reorderable.rememberReorderableLazyListState
import tachiyomi.domain.statistics.model.StatisticsCard
import tachiyomi.domain.statistics.model.StatisticsCardLayout
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Customises one tab of Statistics, along with the daily goal and the recap notifications. Every change counts at once
 * through the callbacks; what is drawn here is kept beside them, so a dragged card follows without waiting for the
 * stored layout to come back.
 */
@Composable
internal fun StatisticsLayoutEditor(
    initial: StatisticsCardLayout,
    initialGoalMinutes: Int,
    initialRecapNotifications: StatsRecapNotifications,
    isOverview: Boolean,
    onDismiss: () -> Unit,
    onLayoutChange: (StatisticsCardLayout) -> Unit,
    onGoalMinutesChange: (Int) -> Unit,
    onRecapNotificationsChange: (StatsRecapNotifications) -> Unit,
) {
    var layout by remember { mutableStateOf(initial) }
    var goalMinutes by remember { mutableIntStateOf(initialGoalMinutes) }
    var recapNotifications by remember { mutableStateOf(initialRecapNotifications) }
    val cards = statisticsCards(isOverview)
    fun sectionCards(group: StatisticsCardGroup) = layout.order.filter { it in cards && it.group == group }

    fun change(changed: StatisticsCardLayout) {
        layout = changed
        onLayoutChange(changed)
    }

    fun change(changed: StatsRecapNotifications) {
        recapNotifications = changed
        onRecapNotificationsChange(changed)
    }

    // Cards only move within their section, so drags and the grip's moves resolve against it.
    fun moveWithinSection(card: StatisticsCard, target: StatisticsCard) {
        if (card.group != target.group) return
        change(layout.move(card, layout.order.indexOf(target) - layout.order.indexOf(card)))
    }
    val listState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        val card = cards.firstOrNull { it.id == from.key } ?: return@rememberReorderableLazyListState
        val target = cards.firstOrNull { it.id == to.key } ?: return@rememberReorderableLazyListState
        moveWithinSection(card, target)
    }
    Sheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(SHEET_HEIGHT_FRACTION)) {
            SheetHeader(
                title = stringResource(MR.strings.statistics_customize),
                actions = { GuideButton(page = "statistics/") },
                titleSuffix = { DataSyncMark(DataGroup.STATISTICS, TextRole.SheetTitle) },
            )
            RowList(
                state = listState,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = KatariTheme.spacing.xl),
            ) {
                StatisticsCardGroup.entries.forEach { group ->
                    val section = sectionCards(group)
                    if (section.isEmpty()) return@forEach
                    item(key = "section-${group.name}") {
                        RowGroupHeader(stringResource(group.label), Modifier.semantics { heading() })
                    }
                    itemsIndexed(section, key = { _, card -> card.id }) { index, card ->
                        val label = stringResource(card.label())
                        val shown = card !in layout.hidden
                        val moves = section.size > 1
                        ReorderableRowGroupItem(
                            state = reorderState,
                            key = card.id,
                            position = RowGroupPosition.of(index, section.size),
                            reorder = ReorderPosition(index, section.size) { to ->
                                moveWithinSection(card, section[to])
                            },
                        ) {
                            SettingsRow(
                                title = label,
                                modifier = Modifier.dragsWithMouse(this@ReorderableRowGroupItem, enabled = moves),
                                subtitle = card.availabilityHint()?.let { stringResource(it) },
                                leading = {
                                    if (moves) {
                                        ReorderHandle(
                                            modifier = Modifier.draggableHandle(),
                                            contentDescription = stringResource(MR.strings.statistics_reorder),
                                        )
                                    } else {
                                        // Keeps the title in line with the cards that have a handle
                                        Spacer(Modifier.size(KatariTheme.sizes.icon))
                                    }
                                },
                                trailing = { Switch(checked = shown, onCheckedChange = null) },
                                role = Role.Switch,
                                onClick = {
                                    val hidden = if (shown) layout.hidden + card else layout.hidden - card
                                    change(layout.copy(hidden = hidden))
                                },
                            )
                        }
                    }
                }
                item(key = "section-goal") {
                    RowGroupHeader(
                        stringResource(MR.strings.statistics_goal_section),
                        Modifier.semantics { heading() },
                    )
                }
                item(key = "daily-goal") {
                    RowGroupItem(position = RowGroupPosition.First) {
                        DailyGoalSetting(
                            goalMinutes = goalMinutes,
                            onGoalMinutesChange = {
                                goalMinutes = it
                                onGoalMinutesChange(it)
                            },
                        )
                    }
                }
                item(key = "monthly-recap") {
                    RowGroupItem(position = RowGroupPosition.Middle) {
                        RecapNotificationSetting(
                            label = stringResource(MR.strings.statistics_monthly_recap),
                            summary = stringResource(
                                if (LocalAppUiGraph.current.shareSheet != null) {
                                    MR.strings.statistics_monthly_recap_summary_share
                                } else {
                                    MR.strings.statistics_monthly_recap_summary
                                },
                            ),
                            enabled = recapNotifications.monthly,
                            onEnabledChange = { change(recapNotifications.copy(monthly = it)) },
                        )
                    }
                }
                item(key = "yearly-recap") {
                    RowGroupItem(position = RowGroupPosition.Last) {
                        RecapNotificationSetting(
                            label = stringResource(MR.strings.statistics_yearly_recap),
                            summary = stringResource(MR.strings.statistics_yearly_recap_summary),
                            enabled = recapNotifications.yearly,
                            onEnabledChange = { change(recapNotifications.copy(yearly = it)) },
                        )
                    }
                }
            }
            SheetActions(
                confirm = null,
                neutral = DialogAction(
                    stringResource(MR.strings.statistics_reset_layout),
                    onClick = { change(StatisticsCardLayout()) },
                    enabled = layout != StatisticsCardLayout(),
                ),
            )
        }
    }
}

@Composable
private fun DailyGoalSetting(goalMinutes: Int, onGoalMinutesChange: (Int) -> Unit) {
    val formatDuration = rememberStatisticsDurationFormatter()
    SettingsRow(
        title = stringResource(MR.strings.statistics_daily_goal),
        below = {
            SegmentedButtons(
                options = DAILY_GOAL_MINUTES,
                selected = goalMinutes,
                onSelect = onGoalMinutesChange,
                label = { minutes ->
                    if (minutes ==
                        0
                    ) {
                        stringResource(MR.strings.off)
                    } else {
                        formatDuration(minutes * 60_000L)
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(top = KatariTheme.spacing.s),
            )
        },
    )
}

@Composable
private fun RecapNotificationSetting(
    label: String,
    summary: String,
    enabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
) {
    SettingsRow(
        title = label,
        subtitle = summary,
        trailing = { Switch(checked = enabled, onCheckedChange = null) },
        role = Role.Switch,
        onClick = { onEnabledChange(!enabled) },
    )
}

private val DAILY_GOAL_MINUTES = listOf(0, 15, 30, 45, 60, 120)

/** How much of the window the sheet takes, so the card list scrolls inside it rather than growing with it. */
private const val SHEET_HEIGHT_FRACTION = 0.9f

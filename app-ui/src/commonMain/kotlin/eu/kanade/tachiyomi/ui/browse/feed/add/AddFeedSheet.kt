package eu.kanade.tachiyomi.ui.browse.feed.add

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import app.katari.core.platform.currentPlatformContext
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Check
import app.katari.icons.materialsymbols.rounded.FilterList
import app.katari.icons.materialsymbols.rounded.KeyboardArrowDown
import app.katari.icons.materialsymbols.rounded.Newsmode
import app.katari.icons.materialsymbols.rounded.Verified
import app.katari.icons.materialsymbols.rounded.VisibilityOff
import app.katari.icons.materialsymbols.roundedfilled.Favorite
import app.katari.presentation.kit.content.Badge
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.InlineIcon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.field.SearchField
import app.katari.presentation.kit.layout.ScreenFrame
import app.katari.presentation.kit.list.RowGroupHeader
import app.katari.presentation.kit.list.RowGroupItem
import app.katari.presentation.kit.list.RowGroupPosition
import app.katari.presentation.kit.list.RowGroupSubheader
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.list.rowGroupItems
import app.katari.presentation.kit.sheet.Sheet
import app.katari.presentation.kit.sheet.SheetHeader
import app.katari.presentation.kit.sheet.SheetListDetail
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.domain.source.interactor.SourceListUiMapper
import eu.kanade.domain.source.model.BUILTIN_LATEST_PRESET_ID
import eu.kanade.domain.source.model.BUILTIN_POPULAR_PRESET_ID
import eu.kanade.domain.source.model.SourceFeed
import eu.kanade.domain.source.model.SourceFeedPreset
import eu.kanade.presentation.browse.components.BaseSourceItem
import eu.kanade.tachiyomi.ui.browse.source.browse.preset.displayName
import eu.kanade.tachiyomi.util.system.LocaleHelper
import tachiyomi.domain.source.model.Source
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Picks a source and one of its presets for a new feed in one sheet, marking the presets that already have a feed. Where
 * the sheet has room, the chosen source's presets sit beside the sources; otherwise a source row unfolds in place to
 * list them. The feeds a source offers itself come first, then those made from its catalogue, which end with a way to
 * build a filtered one once [hasFilters] knows it has filters; the sheet asks for both through [onSourceOpened] when it
 * shows a source's presets. With [initialSourceId] it opens found and unfolded at that source.
 */
@Composable
internal fun AddFeedSheet(
    sources: List<Source>,
    feeds: List<SourceFeed>,
    offeredPresetsFor: (Source) -> List<SourceFeedPreset>,
    cataloguePresetsFor: (Source) -> List<SourceFeedPreset>,
    onSelectPreset: (Source, SourceFeedPreset) -> Unit,
    hasFilters: (Source) -> Boolean,
    onSourceOpened: (Source) -> Unit,
    onCreateFilteredFeed: (Source) -> Unit,
    onDismissRequest: () -> Unit,
    initialSourceId: Long? = null,
) {
    val initialSource = remember { sources.firstOrNull { it.id == initialSourceId } }
    var query by rememberSaveable { mutableStateOf(initialSource?.name.orEmpty()) }
    var expandedSourceKey by rememberSaveable { mutableStateOf(initialSource?.key()) }
    val sourceGroups = remember(sources, query) { SourceListUiMapper.map(sources, query).groups }
    val feedCounts = remember(feeds) { feeds.groupingBy { it.sourceId }.eachCount() }

    Sheet(onDismissRequest = onDismissRequest, frame = ScreenFrame.ListDetail) {
        Column {
            SheetHeader(title = stringResource(MR.strings.browse_feed_add))
            SearchField(
                query = query,
                onQueryChange = { query = it },
                placeholder = stringResource(MR.strings.browse_feed_search_sources),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = KatariTheme.spacing.m, vertical = KatariTheme.spacing.s),
            )
            val shownSources = sourceGroups.flatMap { it.sources }
            // Beside the list, a source is always chosen, so its feeds show before any is pressed
            val chosenSource = shownSources.firstOrNull { it.key() == expandedSourceKey } ?: shownSources.firstOrNull()
            SheetListDetail(
                list = { detailBeside ->
                    val rows = buildList {
                        sourceGroups.forEach { group ->
                            add(AddFeedRow.Language(group.language))
                            group.sources.forEach { source ->
                                val expanded = !detailBeside && expandedSourceKey == source.key()
                                add(AddFeedRow.SourceRow(source, expanded))
                                if (expanded) {
                                    val offered = offeredPresetsFor(source)
                                    if (offered.isNotEmpty()) {
                                        add(AddFeedRow.Subheader(source, AddFeedGroup.Offered))
                                        offered.forEach { add(AddFeedRow.Preset(source, it)) }
                                        add(AddFeedRow.Subheader(source, AddFeedGroup.Catalog))
                                    }
                                    cataloguePresetsFor(source).forEach { add(AddFeedRow.Preset(source, it)) }
                                    if (hasFilters(source)) add(AddFeedRow.Filtered(source))
                                }
                            }
                        }
                    }
                    // Each language is a card of its sources, with an open source's feeds under it in the same card.
                    val positions = RowGroupPosition.ofRuns(rows) { it !is AddFeedRow.Language }
                    val inChosenCard = RowGroupPosition.cardsHolding(positions) { index ->
                        detailBeside && (rows[index] as? AddFeedRow.SourceRow)?.source?.id == chosenSource?.id
                    }
                    rows.forEachIndexed { index, row ->
                        item(key = row.key) {
                            when (row) {
                                is AddFeedRow.Language -> SourceSectionHeader(row.language)
                                is AddFeedRow.SourceRow -> RowGroupItem(
                                    position = checkNotNull(positions[index]),
                                    // A source listed twice, such as last used and pinned, is chosen in both places
                                    selected = detailBeside && row.source.id == chosenSource?.id,
                                    inSelectedCard = inChosenCard[index],
                                ) {
                                    if (row.expanded) LaunchedEffect(row.source.id) { onSourceOpened(row.source) }
                                    val sourceKey = row.source.key()
                                    AddFeedSourceRow(
                                        source = row.source,
                                        feedCount = feedCounts[row.source.id] ?: 0,
                                        expanded = row.expanded.takeUnless { detailBeside },
                                        onClick = {
                                            expandedSourceKey = if (row.expanded) null else sourceKey
                                        },
                                    )
                                }
                                is AddFeedRow.Subheader -> RowGroupItem(
                                    position = checkNotNull(positions[index]),
                                    inSelectedCard = inChosenCard[index],
                                    continuesAbove = true,
                                ) {
                                    RowGroupSubheader(row.group.title(row.source))
                                }
                                is AddFeedRow.Preset -> RowGroupItem(
                                    position = checkNotNull(positions[index]),
                                    inSelectedCard = inChosenCard[index],
                                    continuesAbove = true,
                                ) {
                                    AddFeedPresetRow(
                                        preset = row.preset,
                                        feed = feeds.firstOrNull {
                                            it.sourceId == row.source.id && it.presetId == row.preset.id
                                        },
                                        nested = true,
                                        onClick = { onSelectPreset(row.source, row.preset) },
                                    )
                                }
                                is AddFeedRow.Filtered -> RowGroupItem(
                                    position = checkNotNull(positions[index]),
                                    inSelectedCard = inChosenCard[index],
                                    continuesAbove = true,
                                ) {
                                    FilteredFeedRow(
                                        sourceName = row.source.name,
                                        nested = true,
                                        onClick = { onCreateFilteredFeed(row.source) },
                                    )
                                }
                            }
                        }
                    }
                },
                detail = {
                    if (chosenSource != null) {
                        val offered = offeredPresetsFor(chosenSource)
                        val presetRow: @Composable (SourceFeedPreset) -> Unit = { preset ->
                            AddFeedPresetRow(
                                preset = preset,
                                feed = feeds.firstOrNull {
                                    it.sourceId == chosenSource.id && it.presetId == preset.id
                                },
                                nested = false,
                                onClick = { onSelectPreset(chosenSource, preset) },
                            )
                        }
                        item(key = "chosen-${chosenSource.key()}") {
                            LaunchedEffect(chosenSource.id) { onSourceOpened(chosenSource) }
                            val title = if (offered.isEmpty()) {
                                chosenSource.name
                            } else {
                                AddFeedGroup.Offered.title(chosenSource)
                            }
                            RowGroupHeader(text = title)
                        }
                        if (offered.isNotEmpty()) {
                            rowGroupItems(items = offered, key = { "offered-${it.id}" }, itemContent = presetRow)
                            item(key = "catalog-${chosenSource.key()}") {
                                RowGroupHeader(text = AddFeedGroup.Catalog.title(chosenSource))
                            }
                        }
                        rowGroupItems(
                            // null stands for the filtered-feed row after the presets
                            items = buildList<SourceFeedPreset?> {
                                addAll(cataloguePresetsFor(chosenSource))
                                if (hasFilters(chosenSource)) add(null)
                            },
                            key = { it?.id ?: "filtered" },
                        ) { preset ->
                            if (preset != null) {
                                presetRow(preset)
                            } else {
                                FilteredFeedRow(
                                    sourceName = chosenSource.name,
                                    nested = false,
                                    onClick = { onCreateFilteredFeed(chosenSource) },
                                )
                            }
                        }
                    }
                },
            )
        }
    }
}

private sealed interface AddFeedRow {
    val key: String

    data class Language(val language: String) : AddFeedRow {
        override val key get() = "header-$language"
    }

    data class SourceRow(val source: Source, val expanded: Boolean) : AddFeedRow {
        override val key get() = source.key()
    }

    data class Subheader(val source: Source, val group: AddFeedGroup) : AddFeedRow {
        override val key get() = "${source.key()}-group-$group"
    }

    data class Preset(val source: Source, val preset: SourceFeedPreset) : AddFeedRow {
        override val key get() = "${source.key()}-preset-${preset.id}"
    }

    data class Filtered(val source: Source) : AddFeedRow {
        override val key get() = "${source.key()}-filtered"
    }
}

/** Where a source's feeds come from, named above them where it offers feeds of its own. */
private enum class AddFeedGroup {
    Offered,
    Catalog,
}

@Composable
private fun AddFeedGroup.title(source: Source): String = when (this) {
    AddFeedGroup.Offered -> stringResource(MR.strings.browse_feed_offered_by, source.name)
    AddFeedGroup.Catalog -> stringResource(MR.strings.browse_feed_made_from_catalog)
}

@Composable
private fun SourceSectionHeader(language: String) {
    RowGroupHeader(text = LocaleHelper.getSourceDisplayName(language, currentPlatformContext()))
}

@Composable
private fun AddFeedSourceRow(
    source: Source,
    feedCount: Int,
    expanded: Boolean?,
    onClick: () -> Unit,
) {
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded == true) 180f else 0f,
        animationSpec = KatariTheme.motion.moveSmall(),
        label = "expand",
    )
    BaseSourceItem(
        source = source,
        onClickItem = onClick,
        action = {
            if (source.catalogue?.offersFeeds == true) {
                InlineIcon(
                    imageVector = MaterialSymbols.Rounded.Newsmode,
                    contentDescription = stringResource(MR.strings.browse_feed_source_has_feeds, source.name),
                    role = TextRole.Supporting,
                    tone = ContentTone.Secondary,
                )
            }
            if (feedCount > 0) {
                Badge(text = pluralStringResource(MR.plurals.browse_feed_count, feedCount, feedCount))
            }
            if (expanded != null) {
                Icon(
                    imageVector = MaterialSymbols.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    modifier = Modifier.rotate(arrowRotation),
                )
            }
        },
    )
}

/** A preset's row, marked where [feed], the feed already made of it, is on or off; picking one that's off turns it on. */
@Composable
private fun AddFeedPresetRow(
    preset: SourceFeedPreset,
    feed: SourceFeed?,
    nested: Boolean,
    onClick: () -> Unit,
) {
    SettingsRow(
        title = preset.displayName(),
        leading = { PresetIcon(preset.listingIcon()) },
        nested = nested,
        trailing = feed?.let {
            {
                val tone = if (feed.enabled) ContentTone.Primary else ContentTone.Secondary
                val icon = if (feed.enabled) MaterialSymbols.Rounded.Check else MaterialSymbols.Rounded.VisibilityOff
                Row(
                    horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    InlineIcon(
                        imageVector = icon,
                        contentDescription = null,
                        role = TextRole.Supporting,
                        tone = tone,
                    )
                    Text(
                        text = stringResource(if (feed.enabled) MR.strings.browse_feed_added else MR.strings.off),
                        role = TextRole.Supporting,
                        tone = tone,
                    )
                }
            }
        },
        onClick = onClick,
    )
}

@Composable
private fun FilteredFeedRow(
    sourceName: String,
    nested: Boolean,
    onClick: () -> Unit,
) {
    SettingsRow(
        title = stringResource(MR.strings.browse_feed_filtered),
        subtitle = stringResource(MR.strings.browse_feed_filtered_summary, sourceName),
        leading = { PresetIcon(MaterialSymbols.Rounded.FilterList) },
        onClick = onClick,
        nested = nested,
    )
}

@Composable
private fun PresetIcon(icon: ImageVector) {
    Icon(imageVector = icon, contentDescription = null, tone = ContentTone.Primary)
}

private fun SourceFeedPreset.listingIcon(): ImageVector {
    return when {
        sourceFeedId != null -> MaterialSymbols.Rounded.Newsmode
        id == BUILTIN_POPULAR_PRESET_ID -> MaterialSymbols.RoundedFilled.Favorite
        id == BUILTIN_LATEST_PRESET_ID -> MaterialSymbols.Rounded.Verified
        else -> MaterialSymbols.Rounded.FilterList
    }
}

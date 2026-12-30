package app.katari.presentation.kit.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Info
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.InlineIcon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.focus.FocusFrameOnGroup
import app.katari.presentation.kit.focus.RowFocus
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.layout.RowListScope
import app.katari.presentation.kit.pointer.pressable
import app.katari.presentation.kit.sheet.LocalSheetColumns
import app.katari.presentation.kit.surface.ContentOn
import app.katari.presentation.kit.surface.HorizontalDivider
import app.katari.presentation.kit.surface.OnContainerFill
import app.katari.presentation.kit.surface.Surface
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.surface.Tile
import app.katari.presentation.kit.surface.VerticalDivider
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.LocalContentDimmed
import app.katari.presentation.kit.theme.TextRole
import tachiyomi.core.common.preference.Preference

/**
 * Where a row sits in a group of rows drawn as one card. Lazy lists compose every row as its own item, so the card is
 * drawn slice by slice: the outer rows round their outer corners and every row after the first draws the divider
 * above it.
 */
enum class RowGroupPosition {
    Alone,
    First,
    Middle,
    Last,
    ;

    companion object {
        fun of(index: Int, count: Int): RowGroupPosition = when {
            count == 1 -> Alone
            index == 0 -> First
            index == count - 1 -> Last
            else -> Middle
        }

        /**
         * Positions for a list that alternates runs of rows with other items, such as the date headers between them:
         * each run is one card, and the other items get null.
         */
        fun <T> ofRuns(items: List<T>, isRow: (T) -> Boolean): List<RowGroupPosition?> {
            val positions = arrayOfNulls<RowGroupPosition>(items.size)
            var start = 0
            while (start < items.size) {
                if (!isRow(items[start])) {
                    start++
                    continue
                }
                var end = start
                while (end < items.size && isRow(items[end])) end++
                for (index in start..<end) positions[index] = of(index - start, end - start)
                start = end
            }
            return positions.asList()
        }

        /**
         * For each of [positions], whether its card holds an index [selected] picks, such as the current episode, for
         * [RowGroupItem]'s inSelectedCard on every slice of that card. Null positions belong to no card.
         */
        fun cardsHolding(positions: List<RowGroupPosition?>, selected: (index: Int) -> Boolean): List<Boolean> {
            val holding = BooleanArray(positions.size)
            var start = 0
            positions.forEachIndexed { index, position ->
                if (position == Alone || position == First) start = index
                if (position == Alone || position == Last) {
                    if ((start..index).any(selected)) holding.fill(true, start, index + 1)
                }
            }
            return holding.asList()
        }
    }
}

/** A slice at this position, cut from [card]'s shape: rounded on the card's outer corners only. */
internal fun RowGroupPosition.sliceShape(card: CornerBasedShape): CornerBasedShape {
    val square = CornerSize(0)
    return when (this) {
        RowGroupPosition.Alone -> card
        RowGroupPosition.First -> card.copy(bottomStart = square, bottomEnd = square)
        RowGroupPosition.Middle -> card.copy(square)
        RowGroupPosition.Last -> card.copy(topStart = square, topEnd = square)
    }
}

internal val RowGroupPosition.hasSliceAbove: Boolean
    get() = this == RowGroupPosition.Middle || this == RowGroupPosition.Last

internal val RowGroupPosition.hasSliceBelow: Boolean
    get() = this == RowGroupPosition.First || this == RowGroupPosition.Middle

/**
 * One row's slice of a row group card, the card that groups rows of a lazy list, typically a `RowList`. The rows inside
 * keep their own padding against the card's edge rather than the screen's. [selected] fills the slice, such as the open
 * category in a two-pane settings list, and [inSelectedCard] marks every slice of the card that holds such a row, whose
 * frame then takes the accent. A row that [continuesAbove] belongs to the row above it, such as one update of an
 * expanded group, so no divider separates them. A [done] row, such as a read chapter, loses the card's fill and sits on
 * what is behind the card, so the rows still to do stand out. A [lifted] row is held out of the card, such as while it is dragged to
 * a new place: it becomes a raised card of its own.
 */
@Composable
fun RowGroupItem(
    position: RowGroupPosition,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    inSelectedCard: Boolean = false,
    continuesAbove: Boolean = false,
    done: Boolean = false,
    lifted: Boolean = false,
    content: @Composable () -> Unit,
) {
    if (!LocalRowGroupFramed.current) {
        Box(modifier) { content() }
        return
    }
    val sliceAt = if (lifted) RowGroupPosition.Alone else position
    val shape = sliceAt.sliceShape(MaterialTheme.shapes.large)
    val container = LocalRowGroupContainer.current
    val focus = remember { RowFocus() }
    Surface(
        modifier = modifier
            .padding(horizontal = KatariTheme.spacing.m)
            .rowGroupFocusRing(focus, shape)
            .rowGroupFrame(
                shape = shape,
                continuesAbove = sliceAt.hasSliceAbove,
                continuesBelow = sliceAt.hasSliceBelow,
                selectedCard = inSelectedCard && !lifted,
            ),
        container = when {
            selected -> SurfaceContainer.Selected
            lifted -> container.raised()
            done -> SurfaceContainer.None
            else -> container
        },
        shape = shape,
        shadow = lifted,
    ) {
        Column {
            if (!lifted && !continuesAbove && position.hasSliceAbove) {
                HorizontalDivider()
            }
            CompositionLocalProvider(
                LocalRowInset provides KatariTheme.spacing.l,
                LocalInRowGroup provides true,
            ) {
                FocusFrameOnGroup(focus, content)
            }
        }
    }
}

/**
 * The header above a row group card, lined up with the text inside the card rather than the card's edge. [setting] is
 * the one setting the rows under it choose, such as a reader's theme, whose mark the app shows after the text
 * ([SettingMarks]).
 */
@Composable
fun RowGroupHeader(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    tone: ContentTone = ContentTone.Inherit,
    trailing: (@Composable () -> Unit)? = null,
    setting: Preference<*>? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    val mark = rememberRowSettingMark(setting, text, TextRole.GroupLabel, trailing)
    CompositionLocalProvider(LocalRowInset provides rowGroupTextInset()) {
        SectionHeader(
            text = text,
            modifier = modifier.then(mark.rowModifier),
            icon = icon,
            tone = tone,
            trailing = mark.titleSuffix,
            actions = if (mark.reset != null || actions != null) {
                {
                    mark.reset?.invoke()
                    actions?.invoke(this)
                }
            } else {
                null
            },
        )
    }
}

/**
 * The header above a row group card that sums the group up, such as a day of reading activity: [title] with the
 * group's [value] at its end, such as the day's total time, and [detail] under them, such as a chart of the day's hours
 * beside its time span. With [onClick] it changes what the card under it shows, such as listing the day's sessions,
 * which [onClickLabel] names.
 */
@Composable
fun RowGroupSummaryHeader(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    onClickLabel: String? = null,
    onClick: (() -> Unit)? = null,
    detail: (@Composable RowScope.() -> Unit)? = null,
) {
    val spacing = KatariTheme.spacing
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier.pressable(onClickLabel = onClickLabel, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = rowGroupTextInset())
            .padding(top = spacing.l, bottom = spacing.s),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        TrailingControlsLayout(
            leading = {},
            words = { Text(text = title, role = TextRole.SectionTitle) },
            trailing = { Text(text = value, role = TextRole.SectionTitle, maxLines = 1) },
            leadingGap = KatariTheme.sizes.none,
            trailingGap = spacing.s,
            stackedGap = KatariTheme.sizes.none,
            stackedAtStart = true,
        )
        if (detail != null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.m),
                verticalAlignment = Alignment.CenterVertically,
                content = detail,
            )
        }
    }
}

/**
 * A label inside a row group card that names the rows under it, where the card's rows are one unit that cannot split
 * into cards of their own, such as a source's own heading among a filter group's options.
 */
@Composable
fun RowGroupSubheader(text: String, modifier: Modifier = Modifier) {
    SectionHeader(text = text, modifier = modifier)
}

/**
 * The line between parts of one row group slice, lined up with the rows' text, such as the options before a nested
 * filter group and the group's own header, or an activity session and the list of what it read.
 */
@Composable
fun RowGroupSeparator(modifier: Modifier = Modifier) {
    HorizontalDivider(modifier.padding(horizontal = LocalRowInset.current))
}

/**
 * A note set between row group cards, lined up with the text inside them: how the rows below are used, a card's
 * stand-in when it has nothing to list, or with [showIcon] an explanation under a group. [tone] marks a note that reports
 * a problem, such as a choice that is no longer available.
 */
@Composable
fun RowGroupNote(
    text: String,
    modifier: Modifier = Modifier,
    showIcon: Boolean = false,
    tone: ContentTone = ContentTone.Inherit,
) {
    NoteText(
        text = text,
        showIcon = showIcon,
        tone = tone,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = rowGroupTextInset(), vertical = KatariTheme.spacing.s),
    )
}

/** A note's text, with the info icon beside its first line when [showIcon]. */
@Composable
internal fun NoteText(text: String, showIcon: Boolean, tone: ContentTone, modifier: Modifier = Modifier) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s)) {
        if (showIcon) {
            InlineIcon(
                MaterialSymbols.Rounded.Info,
                contentDescription = null,
                role = TextRole.Supporting,
                tone = if (tone == ContentTone.Error) ContentTone.Error else ContentTone.Secondary,
            )
        }
        Text(text, role = TextRole.Supporting, tone = tone)
    }
}

/** The space between one row group card and the next group below it. */
@Composable
fun RowGroupGap() {
    Spacer(Modifier.height(KatariTheme.spacing.m))
}

/**
 * [rows] as one row group card in a plain column, for a short group composed in one piece rather than as a lazy list's
 * items. In a sheet with two columns of rows they fill the card line by line.
 */
@Composable
fun RowGroup(rows: List<@Composable () -> Unit>, modifier: Modifier = Modifier) {
    val columns = wrappedGroupColumns()
    Column(modifier) {
        if (columns > 1) {
            RowGroupLines(rows, columns, key = null) { it() }
        } else {
            rows.forEachIndexed { index, row ->
                RowGroupItem(position = RowGroupPosition.of(index, rows.size), content = row)
            }
        }
    }
}

/**
 * The rows [content] adds as one row group card in a plain column, for a group whose rows depend on conditions, such
 * as a sheet's filters that only show for some entry types. Conditions are decided when the group is built, so read
 * the state they depend on before it; state a row only displays belongs inside that row. Nothing is drawn when no row
 * is added. In a sheet with two columns of rows they fill the card line by line.
 */
@Composable
fun RowGroup(modifier: Modifier = Modifier, content: RowGroupScope.() -> Unit) {
    val rows = RowGroupScope().apply(content).rows
    if (rows.isEmpty()) return
    val columns = wrappedGroupColumns()
    Column(modifier) {
        if (columns > 1) {
            RowGroupLines(rows, columns, key = { it.key }) { it.content() }
        } else {
            rows.forEachIndexed { index, row ->
                key(row.key ?: index) {
                    RowGroupItem(position = RowGroupPosition.of(index, rows.size), content = row.content)
                }
            }
        }
    }
}

/** How many columns a plain row group's rows wrap into: those of the sheet around it, while its rows are on cards. */
@Composable
private fun wrappedGroupColumns(): Int = if (LocalRowGroupFramed.current) LocalSheetColumns.current else 1

/** [rows] as the lines of one row group card, [columns] rows to a line. */
@Composable
private fun <T> RowGroupLines(
    rows: List<T>,
    columns: Int,
    key: ((T) -> Any?)?,
    content: @Composable (T) -> Unit,
) {
    val lines = rows.chunked(columns)
    lines.forEachIndexed { index, line ->
        RowGroupLine(
            line = line,
            columns = columns,
            first = index == 0,
            last = index == lines.lastIndex,
            shortLineBelow = lines.last().size.takeIf { index == lines.lastIndex - 1 && it < columns } ?: 0,
            modifier = Modifier,
            key = key,
            selected = { false },
            done = { false },
            inSelectedCard = false,
            itemContent = content,
        )
    }
}

class RowGroupScope internal constructor() {
    internal class GroupRow(val key: Any?, val content: @Composable () -> Unit)

    internal val rows = mutableListOf<GroupRow>()

    /** Adds a row to the card. [key] keeps a row's state with it while rows above it come and go. */
    fun row(key: Any? = null, content: @Composable () -> Unit) {
        rows += GroupRow(key, content)
    }
}

// The card's side margin, where content set between cards lines up with their edges.
@Composable
internal fun rowGroupEdgeInset() = if (isBetweenCards()) KatariTheme.spacing.m else LocalRowInset.current

// The card's side margin plus the row inset inside it; unframed rows keep the inset around them.
@Composable
internal fun rowGroupTextInset() = if (isBetweenCards()) {
    KatariTheme.spacing.m + KatariTheme.spacing.l
} else {
    LocalRowInset.current
}

// Chips or a grid of choices may also sit in a card, where they line up with its rows
@Composable
private fun isBetweenCards() = LocalRowGroupFramed.current && !LocalInRowGroup.current

/**
 * The fill of row group cards. A sheet is already raised a step above the screen, so it sets a lighter fill for the
 * cards on it to stand out from the sheet as they do from the screen.
 */
internal val LocalRowGroupContainer = staticCompositionLocalOf { SurfaceContainer.Default }

private fun SurfaceContainer.raised(): SurfaceContainer = when (this) {
    SurfaceContainer.Default -> SurfaceContainer.High
    else -> SurfaceContainer.Highest
}

/**
 * Whether row groups draw as cards. A dialog is already a card around its content, so groups inside it, such as a
 * shared editor that is also shown on a sheet, are drawn as plain rows.
 */
internal val LocalRowGroupFramed = staticCompositionLocalOf { true }

/**
 * [content] as rows laid straight on a panel, without row group cards, such as the controls of a side panel's editor.
 * Group headers and chip groups inside then line up with the rows rather than with the edges of cards that aren't
 * there. A dialog does this for its content by itself.
 */
@Composable
fun PlainRows(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalRowGroupFramed provides false, content = content)
}

/**
 * Whether rows sit in a dialog. Their touch area and selected fill then reach into the dialog's margin with rounded
 * corners, so the fill doesn't touch the text while the text stays lined up with the title.
 */
internal val LocalInDialog = staticCompositionLocalOf { false }

/** Rows inside a row group card set their icon on a tonal tile, as the card already separates them from the screen. */
internal val LocalInRowGroup = staticCompositionLocalOf { false }

@Composable
internal fun RowIconTile(icon: ImageVector, alert: Boolean = false) {
    val dimmed = LocalContentDimmed.current
    if (!dimmed && !alert) {
        Tile(Modifier.size(IconTileSize)) { Icon(icon, contentDescription = null) }
        return
    }
    Surface(
        container = if (dimmed) SurfaceContainer.Disabled else SurfaceContainer.ErrorContainer,
        shape = KatariTheme.shapes.small,
    ) {
        Box(modifier = Modifier.size(IconTileSize), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null)
        }
    }
}

private val IconTileSize = 40.dp

/**
 * [items] as one row group card, each row a [RowGroupItem] slice in its place that animates as the list changes.
 * [selected] fills a row's slice, such as the open category in a two-pane settings list, and [done] takes its fill
 * away, such as a read chapter's. In a [RowList] whose groups
 * wrap into columns ([RowListScope.groupColumns]), the rows fill the card line by line instead, each line one item of
 * the list that is as tall as its tallest row.
 */
fun <T> LazyListScope.rowGroupItems(
    items: List<T>,
    key: ((T) -> Any)? = null,
    contentType: (T) -> Any? = { null },
    selected: (T) -> Boolean = { false },
    done: (T) -> Boolean = { false },
    itemContent: @Composable (T) -> Unit,
) {
    val columns = (this as? RowListScope)?.groupColumns ?: 1
    val inSelectedCard = items.any(selected)
    if (columns > 1) {
        val lines = items.chunked(columns)
        itemsIndexed(
            items = lines,
            key = key?.let { { _, line -> it(line.first()) } },
            contentType = { _, line -> contentType(line.first()) },
        ) { index, line ->
            RowGroupLine(
                line = line,
                columns = columns,
                first = index == 0,
                last = index == lines.lastIndex,
                shortLineBelow = lines.last().size.takeIf { index == lines.lastIndex - 1 && it < columns } ?: 0,
                modifier = itemMotion(),
                key = key,
                selected = selected,
                done = done,
                inSelectedCard = inSelectedCard,
                itemContent = itemContent,
            )
        }
        return
    }
    itemsIndexed(
        items = items,
        key = key?.let { { _, item -> it(item) } },
        contentType = { _, item -> contentType(item) },
    ) { index, item ->
        RowGroupItem(
            position = RowGroupPosition.of(index, items.size),
            modifier = itemMotion(),
            selected = selected(item),
            inSelectedCard = inSelectedCard,
            done = done(item),
        ) {
            itemContent(item)
        }
    }
}

/**
 * One line of a row group card whose rows wrap into [columns]. The line draws its part of the card: the first and last
 * lines round their outer corners, and the line above a short last line, which holds [shortLineBelow] rows, rounds the
 * corner the short line leaves bare. [inSelectedCard] draws the card's frame in the accent.
 */
@Composable
private fun <T> RowGroupLine(
    line: List<T>,
    columns: Int,
    first: Boolean,
    last: Boolean,
    shortLineBelow: Int,
    modifier: Modifier,
    key: ((T) -> Any?)?,
    selected: (T) -> Boolean,
    done: (T) -> Boolean,
    inSelectedCard: Boolean,
    itemContent: @Composable (T) -> Unit,
) {
    val large = MaterialTheme.shapes.large
    val square = CornerSize(0)
    val shape = large.copy(
        topStart = if (first) large.topStart else square,
        topEnd = if (first) large.topEnd else square,
        bottomStart = if (last) large.bottomStart else square,
        bottomEnd = if (last || shortLineBelow > 0) large.bottomEnd else square,
    )
    val container = LocalRowGroupContainer.current
    fun fillOf(item: T) = when {
        selected(item) -> SurfaceContainer.Selected
        done(item) -> SurfaceContainer.None
        else -> container
    }
    val focus = remember(line.size) { List(line.size) { RowFocus() } }
    // The focused cell's share of the card's corners
    val ringColumn = focus.indexOfFirst { it.focused }.coerceAtLeast(0)
    val ringShape = large.copy(
        topStart = if (first && ringColumn == 0) large.topStart else square,
        topEnd = if (first && ringColumn == line.lastIndex) large.topEnd else square,
        bottomStart = if (last && ringColumn == 0) large.bottomStart else square,
        bottomEnd = if ((last || shortLineBelow > 0) && ringColumn == line.lastIndex) large.bottomEnd else square,
    )
    Row(modifier.padding(horizontal = KatariTheme.spacing.m)) {
        Surface(
            modifier = Modifier
                .weight(line.size.toFloat())
                .rowGroupFocusRing(focus[ringColumn], ringShape) {
                    val cellStart = size.width * ringColumn / line.size
                    val cellEnd = size.width * (ringColumn + 1) / line.size
                    if (layoutDirection == LayoutDirection.Ltr) {
                        Rect(cellStart, 0f, cellEnd, size.height)
                    } else {
                        Rect(size.width - cellEnd, 0f, size.width - cellStart, size.height)
                    }
                }
                .rowGroupFrame(
                    shape = shape,
                    continuesAbove = !first,
                    continuesBelow = !last && shortLineBelow == 0,
                    selectedCard = inSelectedCard,
                    openBottomFraction = shortLineBelow.toFloat() / columns,
                ),
            // Each cell has a fill of its own, as a done one shows what is behind the card
            container = SurfaceContainer.None,
            shape = shape,
        ) {
            Column {
                if (!first) HorizontalDivider()
                RowGroupLineCells(
                    count = line.size,
                    fill = { column ->
                        Surface(container = fillOf(line[column])) {}
                    },
                    cell = { column ->
                        val item = line[column]
                        key(key?.invoke(item) ?: column) {
                            CompositionLocalProvider(
                                LocalRowInset provides KatariTheme.spacing.l,
                                LocalInRowGroup provides true,
                            ) {
                                FocusFrameOnGroup(focus[column]) {
                                    val fill = fillOf(item)
                                    OnContainerFill(fill) { ContentOn(fill) { itemContent(item) } }
                                }
                            }
                        }
                    },
                )
            }
        }
        if (line.size < columns) Spacer(Modifier.weight((columns - line.size).toFloat()))
    }
}

/**
 * [count] cells side by side in equal columns, as tall as the tallest. Rows are measured as a list measures them, then
 * each cell's [fill] and the line between columns are stretched to the line's height, so a short row's slice still
 * reaches the next line. The column lines sit over the cells' edges rather than beside them, so the columns of a short
 * line stay under those of a full one.
 */
@Composable
private fun RowGroupLineCells(
    count: Int,
    fill: @Composable (column: Int) -> Unit,
    cell: @Composable (column: Int) -> Unit,
) {
    val rowCells = remember(count) { arrayOfNulls<RowCell>(count) }
    Layout(
        contents = listOf(
            { repeat(count) { fill(it) } },
            {
                repeat(count) { column ->
                    val rowCell = remember { RowCell() }
                    rowCells[column] = rowCell
                    Box {
                        CompositionLocalProvider(LocalRowCell provides rowCell) { cell(column) }
                    }
                }
            },
            { repeat(count - 1) { VerticalDivider() } },
        ),
    ) { (fills, cells, dividers), constraints ->
        val width = constraints.maxWidth
        val starts = List(count + 1) { width * it / count }
        val widths = List(count) { starts[it + 1] - starts[it] }
        val cellPlaceables = cells.mapIndexed { column, cell ->
            cell.measure(Constraints(minWidth = widths[column], maxWidth = widths[column]))
        }
        val height = cellPlaceables.maxOfOrNull { it.height } ?: 0
        rowCells.forEach { it?.height = height }
        val fillPlaceables = fills.mapIndexed { column, fill ->
            fill.measure(Constraints.fixed(widths[column], height))
        }
        val dividerPlaceables = dividers.map {
            it.measure(Constraints(maxWidth = width, minHeight = height, maxHeight = height))
        }
        layout(width, height) {
            fillPlaceables.forEachIndexed { column, placeable -> placeable.placeRelative(starts[column], 0) }
            cellPlaceables.forEachIndexed { column, placeable -> placeable.placeRelative(starts[column], 0) }
            dividerPlaceables.forEachIndexed { index, placeable -> placeable.placeRelative(starts[index + 1], 0) }
        }
    }
}

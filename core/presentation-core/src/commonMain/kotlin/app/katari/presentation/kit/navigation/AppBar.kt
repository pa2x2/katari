package app.katari.presentation.kit.navigation

import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutIdParentData
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.ArrowBack
import app.katari.icons.materialsymbols.rounded.Close
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.content.isTextLarge
import app.katari.presentation.kit.layout.LocalScreenFrameMargin
import app.katari.presentation.kit.list.rememberRowSettingMark
import app.katari.presentation.kit.surface.LocalPillsGiveWay
import app.katari.presentation.kit.surface.Surface
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.surface.colors
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.presentation.kit.window.LocalScreenTitles
import app.katari.presentation.kit.window.ReportScreenTitle
import tachiyomi.core.common.preference.Preference
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * A screen's top bar. While [actionModeCounter] is above zero the bar switches to action mode: it says how
 * many are selected and shows a cancel button and [actionModeActions] on a raised container. [title] names the screen
 * to its window.
 */
@Composable
fun AppBar(
    title: String?,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    navigateUp: (() -> Unit)? = null,
    navigationIcon: ImageVector? = null,
    actions: @Composable RowScope.() -> Unit = {},
    actionModeCounter: Int = 0,
    onCancelActionMode: () -> Unit = {},
    actionModeActions: @Composable RowScope.() -> Unit = {},
) {
    val isActionMode = actionModeCounter > 0
    AppBarLayout(
        modifier = modifier,
        titleContent = {
            if (isActionMode) {
                AppBarTitle(stringResource(MR.strings.selected_count, actionModeCounter))
            } else {
                AppBarTitle(title, subtitle = subtitle)
            }
        },
        navigateUp = navigateUp,
        navigationIcon = navigationIcon,
        actions = {
            if (isActionMode) actionModeActions() else actions()
        },
        isActionMode = isActionMode,
        onCancelActionMode = onCancelActionMode,
        containerAlpha = null,
    )
}

/**
 * [containerAlpha] fades a raised container in over content drawn behind the bar, such as an entry's cover; null keeps
 * the plain fill. Action mode always shows the raised container fully.
 *
 * An [AppBarTitle] in [titleContent] names the screen to its window.
 */
@Composable
fun AppBar(
    titleContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigateUp: (() -> Unit)? = null,
    navigationIcon: ImageVector? = null,
    actions: @Composable RowScope.() -> Unit = {},
    isActionMode: Boolean = false,
    onCancelActionMode: () -> Unit = {},
    containerAlpha: (() -> Float)? = null,
) {
    AppBarLayout(
        titleContent = titleContent,
        modifier = modifier,
        navigateUp = navigateUp,
        navigationIcon = navigationIcon,
        actions = actions,
        isActionMode = isActionMode,
        onCancelActionMode = onCancelActionMode,
        containerAlpha = containerAlpha,
    )
}

/**
 * [titleMinWidth] is the room the title keeps beside the actions, such as a search field's; actions that would take
 * it fold into the overflow menu.
 */
@Composable
internal fun AppBarLayout(
    titleContent: @Composable () -> Unit,
    modifier: Modifier,
    navigateUp: (() -> Unit)?,
    navigationIcon: ImageVector?,
    actions: @Composable RowScope.() -> Unit,
    isActionMode: Boolean,
    onCancelActionMode: () -> Unit,
    containerAlpha: (() -> Float)?,
    titleMinWidth: Dp = 0.dp,
) {
    val screenTitle = if (LocalScreenTitles.current != null) remember { AppBarScreenTitle() } else null
    screenTitle?.let { ReportScreenTitle(it.title) }
    val screenActions = LocalScreenActions.current
    // The screen's actions are this bar's alone: a bar in a sheet or dialog opened from it doesn't repeat them
    CompositionLocalProvider(
        LocalAppBarScreenTitle provides screenTitle?.takeUnless { isActionMode },
        LocalScreenActions provides emptyList(),
    ) {
        AppBarLayoutContent(
            titleContent = titleContent,
            modifier = modifier.testTag(APP_BAR_TEST_TAG),
            navigateUp = navigateUp,
            navigationIcon = navigationIcon,
            actions = {
                val row = this
                AppBarActionsRow {
                    row.actions()
                    if (!isActionMode && screenActions.isNotEmpty()) AppBarScreenActions(screenActions)
                }
            },
            isActionMode = isActionMode,
            onCancelActionMode = onCancelActionMode,
            containerAlpha = containerAlpha,
            titleMinWidth = titleMinWidth,
        )
    }
}

// UI automation, such as the showcase capture scenes, finds the bar by this to keep what it scrolls to out from under it.
private const val APP_BAR_TEST_TAG = "app_bar"

/**
 * The title the bar's [AppBarTitle] last showed outside action mode, which names the screen to its window: action mode
 * shows a count instead, and search a field, while the screen is still what the title named.
 */
private class AppBarScreenTitle {
    var title by mutableStateOf<String?>(null)
}

/**
 * The container of the [Scaffold] whose top bar this is. A plain bar takes its fill, so it reads as the top of the
 * screen under it, such as two-pane settings' list pane on its own container, rather than a strip of another colour.
 */
internal val LocalAppBarContainer = staticCompositionLocalOf { SurfaceContainer.Surface }

/** Null in action mode, so the count shown then doesn't name the screen, and in windows that show no screen titles. */
private val LocalAppBarScreenTitle = staticCompositionLocalOf<AppBarScreenTitle?> { null }

@Composable
private fun AppBarLayoutContent(
    titleContent: @Composable () -> Unit,
    modifier: Modifier,
    navigateUp: (() -> Unit)?,
    navigationIcon: ImageVector?,
    actions: @Composable RowScope.() -> Unit,
    isActionMode: Boolean,
    onCancelActionMode: () -> Unit,
    containerAlpha: (() -> Float)?,
    titleMinWidth: Dp,
) {
    val colors = KatariTheme.colors
    val containerColor = when {
        isActionMode -> colors.surfaceContainer
        containerAlpha != null -> colors.surfaceContainer.copy(alpha = containerAlpha())
        else -> LocalAppBarContainer.current.colors(colors).first
    }
    val navigation = @Composable {
        if (isActionMode) {
            IconButton(
                icon = MaterialSymbols.Rounded.Close,
                contentDescription = stringResource(MR.strings.action_cancel),
                onClick = onCancelActionMode,
            )
        } else if (navigateUp != null) {
            UpButton(onClick = navigateUp, icon = navigationIcon)
        }
    }
    AppBarRow(
        navigation = navigation,
        title = titleContent,
        actions = actions,
        containerColor = containerColor,
        titleMinWidth = titleMinWidth,
        modifier = modifier,
    )
}

/** Names the screen to its window by [title], for a bar whose title shows as something else, such as a search field. */
@Composable
internal fun ReportAppBarTitle(title: String?) {
    LocalAppBarScreenTitle.current?.let { screenTitle -> SideEffect { screenTitle.title = title } }
}

/**
 * A title for an [AppBar]'s title slot, over an optional [subtitle], such as Notes over the name of the entry they are
 * about. [titleSuffix] follows the title, such as the mark of a setting kept per profile. [setting] is the setting the
 * whole page chooses, such as a language picker's, whose mark the app shows after that. It names the screen to its window.
 */
@Composable
fun AppBarTitle(
    title: String?,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    titleSuffix: @Composable (() -> Unit)? = null,
    setting: Preference<*>? = null,
) {
    ReportAppBarTitle(title)
    val mark = rememberRowSettingMark(setting, title.orEmpty(), TextRole.ScreenTitle, titleSuffix)
    Layout(modifier = modifier, measurePolicy = TitleOverSubtitle, content = {
        title?.let {
            Row(
                modifier = mark.rowModifier,
                horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = it,
                    modifier = Modifier.weight(1f, fill = false),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                mark.titleSuffix?.let { suffix ->
                    CompositionLocalProvider(LocalPillsGiveWay provides isTextLarge, content = suffix)
                }
            }
        }
        subtitle?.let {
            Text(
                text = it,
                modifier = Modifier.layoutId(SUBTITLE).basicMarquee(repeatDelayMillis = 2_000),
                role = TextRole.Body,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    })
}

private const val SUBTITLE = "subtitle"

/**
 * Stacks a bar's title over its subtitle. Asked how wide it would be, it answers with the title alone: the subtitle
 * scrolls when it runs longer than its room, so it claims none of the bar from the actions, while the title does.
 */
private object TitleOverSubtitle : MeasurePolicy {
    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val placeables = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        val width = (placeables.maxOfOrNull { it.width } ?: 0).coerceIn(constraints.minWidth, constraints.maxWidth)
        val height = placeables.sumOf { it.height }.coerceIn(constraints.minHeight, constraints.maxHeight)
        return layout(width, height) {
            var y = 0
            placeables.forEach {
                it.placeRelative(0, y)
                y += it.height
            }
        }
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int =
        measurables.filterNot { it.isSubtitle }.maxOfOrNull { it.minIntrinsicWidth(height) } ?: 0

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int =
        measurables.filterNot { it.isSubtitle }.maxOfOrNull { it.maxIntrinsicWidth(height) } ?: 0

    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int =
        measurables.sumOf { it.minIntrinsicHeight(width) }

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int =
        measurables.sumOf { it.maxIntrinsicHeight(width) }

    private val IntrinsicMeasurable.isSubtitle get() = (parentData as? LayoutIdParentData)?.layoutId == SUBTITLE
}

/** The back arrow, or [icon] where "up" means something else, such as closing a full-screen editor. */
@Composable
fun UpButton(onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    IconButton(
        icon = icon ?: MaterialSymbols.AutoMirroredRounded.ArrowBack,
        contentDescription = stringResource(MR.strings.action_bar_up_description),
        onClick = onClick,
        modifier = modifier,
    )
}

/**
 * Content under an [AppBar] in the same top bar, such as filter chips or a summary line, kept clear of the system bars,
 * a camera cutout and a side dock, and inside the screen's frame, like the bar's own contents. It is filled like the
 * bar, so content scrolling under the top bar stays hidden; [actionMode] matches the raised fill of a bar in action
 * mode. Use it instead of a surface or row of your own under the bar.
 */
@Composable
fun AppBarExtension(modifier: Modifier = Modifier, actionMode: Boolean = false, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        container = if (actionMode) SurfaceContainer.Default else LocalAppBarContainer.current,
    ) {
        Box(modifier = Modifier.windowInsetsPadding(AppBarInsets.only(WindowInsetsSides.Horizontal))) {
            content()
        }
    }
}

// The bars, a camera cutout, a side dock and the screen frame's margins, as the content under the bar is inset by, so
// the bar's contents line up with it, at the top or the bottom of the screen. The dock's room and the margins are added rather than combined: the dock sits
// inside the other insets, and the frame is centred in the room they leave.
internal val AppBarInsets: WindowInsets
    @Composable get() {
        val dock = LocalDockClearance.current.start
        val margins = LocalScreenFrameMargin.current
        val frameInsets = if (LocalLayoutDirection.current == LayoutDirection.Ltr) {
            WindowInsets(left = dock + margins.start, right = margins.end)
        } else {
            WindowInsets(left = margins.end, right = dock + margins.start)
        }
        return WindowInsets.systemBars.union(WindowInsets.displayCutout).add(frameInsets)
    }

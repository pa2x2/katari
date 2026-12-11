package app.katari.presentation.kit.navigation

import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.ArrowBack
import app.katari.icons.materialsymbols.rounded.Close
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.layout.LocalScreenFrameMargin
import app.katari.presentation.kit.surface.Surface
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.surface.colors
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.presentation.kit.window.LocalScreenTitles
import app.katari.presentation.kit.window.ReportScreenTitle
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * A screen's top bar. While [actionModeCounter] is above zero the bar switches to action mode: it shows the count,
 * a cancel button and [actionModeActions] on a raised container. [title] names the screen to its window.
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
    overlay: Boolean = false,
) {
    val isActionMode = actionModeCounter > 0
    AppBarLayout(
        modifier = modifier,
        titleContent = {
            if (isActionMode) {
                AppBarTitle(actionModeCounter.toString())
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
        overlay = overlay,
    )
}

/**
 * [containerAlpha] fades a raised container in over content drawn behind the bar, such as an entry's cover; null keeps
 * the plain fill. [overlay] lays the bar over pages on the see-through chrome container. Action
 * mode always shows the raised container fully.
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
    overlay: Boolean = false,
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
        overlay = overlay,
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
    overlay: Boolean,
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
                val hasNavigation = isActionMode || navigateUp != null
                AppBarActionsRow(reservedWidth = titleStartWidth(hasNavigation) + titleMinWidth) {
                    row.actions()
                    if (!isActionMode && screenActions.isNotEmpty()) AppBarScreenActions(screenActions)
                }
            },
            isActionMode = isActionMode,
            onCancelActionMode = onCancelActionMode,
            containerAlpha = containerAlpha,
            overlay = overlay,
        )
    }
}

// Material's bar measures its actions first and gives the title what is left after the room before it: a 4dp inset and
// the 48dp up button, or a 12dp inset without one, then the title's own 4dp padding on each side.
private fun titleStartWidth(hasNavigation: Boolean): Dp = (if (hasNavigation) 4.dp + 48.dp else 12.dp) + 8.dp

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
    overlay: Boolean,
) {
    val colors = KatariTheme.colors
    val containerColor = when {
        isActionMode -> colors.surfaceContainer
        overlay -> colors.chrome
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
    TopAppBar(
        modifier = modifier,
        navigationIcon = navigation,
        title = titleContent,
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = containerColor,
            scrolledContainerColor = containerColor,
        ),
        windowInsets = AppBarInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
    )
}

@Composable
fun AppBarTitle(
    title: String?,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    titleSuffix: @Composable (() -> Unit)? = null,
) {
    LocalAppBarScreenTitle.current?.let { screenTitle -> SideEffect { screenTitle.title = title } }
    Column(modifier = modifier) {
        title?.let {
            Row(
                horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = it,
                    modifier = Modifier.weight(1f, fill = false),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                titleSuffix?.invoke()
            }
        }
        subtitle?.let {
            Text(
                text = it,
                modifier = Modifier.basicMarquee(repeatDelayMillis = 2_000),
                role = TextRole.Body,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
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
 * mode.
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

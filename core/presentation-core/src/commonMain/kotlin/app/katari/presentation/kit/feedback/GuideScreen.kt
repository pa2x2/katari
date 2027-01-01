package app.katari.presentation.kit.feedback

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.LayoutDirection
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Palette
import app.katari.icons.materialsymbols.rounded.RocketLaunch
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.layout.FramedContent
import app.katari.presentation.kit.layout.FramedScrollColumn
import app.katari.presentation.kit.navigation.ActionButtons
import app.katari.presentation.kit.navigation.BottomActionBar
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.progress.LinearProgressIndicator
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** What one page of a [GuideScreen] is about: the art, heading and line above its content. */
@Immutable
class GuidePageHeading(val art: PageArt, val heading: String, val subtitle: String? = null) {
    constructor(icon: ImageVector, heading: String, subtitle: String? = null) :
        this(PageArt.Symbol(icon), heading, subtitle)
}

/**
 * A guide of several pages a person goes through in order, such as the first-run setup. A progress bar at the top says
 * how far along the guide [page] is; each page's [heading] and [content] slide in together; the bottom bar goes on with
 * [nextText], with an optional way past the page, such as Skip, before it.
 */
@Composable
fun GuideScreen(
    page: Int,
    pageCount: Int,
    heading: @Composable (page: Int) -> GuidePageHeading,
    nextText: String,
    onNextClick: () -> Unit,
    canGoNext: Boolean = true,
    skipText: String? = null,
    onSkipClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.(page: Int) -> Unit,
) {
    Scaffold(
        bottomBar = {
            // No app bar to take them in a short window: the bar keeps them, with less room around
            BottomActionBar {
                ActionButtons(
                    infoActions(
                        acceptText = nextText,
                        onAcceptClick = onNextClick,
                        canAccept = canGoNext,
                        rejectText = skipText,
                        onRejectClick = onSkipClick,
                    ),
                    Modifier.weight(1f),
                )
            }
        },
    ) { paddingValues ->
        Column(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
            FramedContent { GuideProgress(page = page, pageCount = pageCount) }
            val motion = KatariTheme.motion
            val isRightToLeft = LocalLayoutDirection.current == LayoutDirection.Rtl
            AnimatedContent(
                targetState = page,
                modifier = Modifier.weight(1f),
                transitionSpec = {
                    val direction = if ((targetState > initialState) != isRightToLeft) 1 else -1
                    val enter = slideInHorizontally(motion.move()) { direction * it / SLIDE_FRACTION }
                    val exit = slideOutHorizontally(motion.move()) { -direction * it / SLIDE_FRACTION }
                    (enter + fadeIn(motion.fade())) togetherWith (exit + fadeOut(motion.fade()))
                },
                label = "guidePage",
            ) { shown ->
                val pageHeading = heading(shown)
                FramedScrollColumn(modifier = Modifier.fillMaxWidth()) {
                    InfoPage(
                        art = pageHeading.art,
                        headingText = pageHeading.heading,
                        subtitleText = pageHeading.subtitle,
                        topPadding = PaddingValues(top = KatariTheme.spacing.xl),
                        content = { content(shown) },
                    )
                }
            }
        }
    }
}

/** How far along the guide is, as a bar and "2 of 6". */
@Composable
private fun GuideProgress(page: Int, pageCount: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = KatariTheme.spacing.l, end = KatariTheme.spacing.l, top = KatariTheme.spacing.l),
        horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LinearProgressIndicator(
            modifier = Modifier.weight(1f),
            progress = { (page + 1f) / pageCount },
        )
        Text(
            text = stringResource(MR.strings.position_of_count, page + 1, pageCount),
            role = TextRole.Supporting,
        )
    }
}

// The pages slide by a quarter of the width as they cross-fade.
private const val SLIDE_FRACTION = 4

@PreviewLightDark
@Composable
private fun GuideScreenPreview() {
    GuideScreen(
        page = 1,
        pageCount = 4,
        heading = {
            if (it == 0) {
                GuidePageHeading(MaterialSymbols.Rounded.RocketLaunch, "Welcome", "Subtitle")
            } else {
                GuidePageHeading(MaterialSymbols.Rounded.Palette, "Appearance", "Subtitle")
            }
        },
        nextText = "Next",
        onNextClick = {},
        skipText = "Skip",
        onSkipClick = {},
    ) {
        Text("Page $it")
    }
}

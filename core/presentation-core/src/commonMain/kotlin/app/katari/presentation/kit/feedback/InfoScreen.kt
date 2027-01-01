package app.katari.presentation.kit.feedback

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Newspaper
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.content.alignedInLayout
import app.katari.presentation.kit.content.inDirectionOf
import app.katari.presentation.kit.layout.FramedScrollColumn
import app.katari.presentation.kit.mascot.Pon
import app.katari.presentation.kit.mascot.PonCut
import app.katari.presentation.kit.mascot.PonPose
import app.katari.presentation.kit.navigation.ActionButtons
import app.katari.presentation.kit.navigation.BottomActionBar
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.navigation.ScreenAction
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.inTitleFonts

/** What heads an [InfoScreen] or a [GuideScreen] page, above its heading. */
@Immutable
sealed interface PageArt {
    /** An icon naming what the page is about, such as a palette for appearance settings. */
    class Symbol(val icon: ImageVector) : PageArt

    /** Pon in [pose], for a page that speaks for Katari itself, such as a welcome or a crash. */
    class Mascot(val pose: PonPose) : PageArt
}

/**
 * A full screen that explains something and asks to accept it, such as onboarding or a crash report, headed by its
 * [art]: an icon, or Pon for a page that speaks for Katari itself. [content] runs the full width below the heading, so
 * it lays out its parts in row group cards like any other page. An alternative action sits between rejecting and
 * accepting, for a third way on such as fixing the cause elsewhere.
 */
@Composable
fun InfoScreen(
    art: PageArt,
    headingText: String,
    subtitleText: String,
    acceptText: String,
    onAcceptClick: () -> Unit,
    canAccept: Boolean = true,
    rejectText: String? = null,
    onRejectClick: (() -> Unit)? = null,
    alternativeText: String? = null,
    onAlternativeClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Scaffold(
        bottomBar = {
            BottomActionBar {
                ActionButtons(
                    infoActions(
                        acceptText = acceptText,
                        onAcceptClick = onAcceptClick,
                        canAccept = canAccept,
                        rejectText = rejectText,
                        onRejectClick = onRejectClick,
                        alternativeText = alternativeText,
                        onAlternativeClick = onAlternativeClick,
                    ),
                    Modifier.weight(1f),
                )
            }
        },
    ) { paddingValues ->
        // Status bar scrim
        Box(
            modifier = Modifier
                .zIndex(2f)
                .background(KatariTheme.colors.background.copy(alpha = STATUS_BAR_SCRIM_ALPHA))
                .fillMaxWidth()
                .height(paddingValues.calculateTopPadding()),
        )

        FramedScrollColumn(modifier = Modifier.fillMaxWidth(), contentPadding = paddingValues) {
            InfoPage(art = art, headingText = headingText, subtitleText = subtitleText, content = content)
        }
    }
}

/** The bottom bar's buttons of an [InfoScreen] or a [GuideScreen] page: reject, the alternative, then accept. */
internal fun infoActions(
    acceptText: String,
    onAcceptClick: () -> Unit,
    canAccept: Boolean,
    rejectText: String?,
    onRejectClick: (() -> Unit)?,
    alternativeText: String? = null,
    onAlternativeClick: (() -> Unit)? = null,
): List<ScreenAction> = listOfNotNull(
    onRejectClick?.let { onClick -> rejectText?.let { ScreenAction(it, onClick, ButtonStyle.Tonal) } },
    onAlternativeClick?.let { onClick -> alternativeText?.let { ScreenAction(it, onClick, ButtonStyle.Tonal) } },
    ScreenAction(acceptText, onAcceptClick, enabled = canAccept),
)

/** An [InfoScreen]'s or [GuideScreen] page's icon, heading and subtitle above its [content]. */
@Composable
internal fun InfoPage(
    art: PageArt,
    headingText: String,
    subtitleText: String?,
    modifier: Modifier = Modifier,
    topPadding: PaddingValues = PaddingValues(top = 48.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.padding(topPadding).padding(bottom = KatariTheme.spacing.l)) {
        Column(modifier = Modifier.padding(horizontal = KatariTheme.spacing.l)) {
            when (art) {
                is PageArt.Symbol -> Icon(
                    imageVector = art.icon,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(bottom = KatariTheme.spacing.s)
                        .size(48.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                is PageArt.Mascot -> Pon(art.pose, PonCut.Bust, Modifier.padding(bottom = KatariTheme.spacing.s))
            }
            Text(
                text = inTitleFonts(headingText),
                style = MaterialTheme.typography.headlineLarge.alignedInLayout().inDirectionOf(headingText),
            )
            if (subtitleText != null) {
                Text(
                    text = subtitleText,
                    modifier = Modifier.padding(vertical = KatariTheme.spacing.s),
                    color = KatariTheme.colors.onSurfaceVariant,
                    style = MaterialTheme.typography.titleSmall.alignedInLayout().inDirectionOf(subtitleText),
                )
            }
        }
        // The gap a subtitle leaves below itself, where there is one
        val contentGap = if (subtitleText == null) KatariTheme.spacing.l else KatariTheme.spacing.s
        Column(modifier = Modifier.padding(top = contentGap), content = content)
    }
}

@PreviewLightDark
@Composable
private fun InfoScaffoldPreview() {
    InfoScreen(
        art = PageArt.Symbol(MaterialSymbols.Rounded.Newspaper),
        headingText = "Heading",
        subtitleText = "Subtitle",
        acceptText = "Accept",
        onAcceptClick = {},
        rejectText = "Reject",
        onRejectClick = {},
    ) {
        Text("Hello world")
    }
}

// Content scrolled under the status bar stays faintly visible through the scrim.
private const val STATUS_BAR_SCRIM_ALPHA = 0.78f

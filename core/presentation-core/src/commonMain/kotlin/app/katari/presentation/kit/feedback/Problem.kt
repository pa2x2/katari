package app.katari.presentation.kit.feedback

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Public
import app.katari.icons.materialsymbols.rounded.Refresh
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.button.SharedButtonRow
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.MouseSelectableText
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.focus.firstKeyLandsHere
import app.katari.presentation.kit.focus.takesOffer
import app.katari.presentation.kit.layout.LocalContentSides
import app.katari.presentation.kit.layout.sidesPadding
import app.katari.presentation.kit.mascot.Pon
import app.katari.presentation.kit.mascot.PonCut
import app.katari.presentation.kit.mascot.PonPose
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.surface.Card
import app.katari.presentation.kit.surface.Surface
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.presentation.kit.window.currentWindowLayout

/** A way out of a problem. The first action of a problem is its main one. */
data class ProblemAction(
    val label: String,
    val onClick: () -> Unit,
    val icon: ImageVector? = null,
)

/**
 * A full screen saying that what the user opened can't be shown, such as a chapter its source refused. The bar names
 * what was being opened ([title] and [subtitle]) and leads back; the centre is a [ProblemContent]. A problem inside
 * content that keeps showing is a [ProblemCard].
 */
@Composable
fun ProblemScreen(
    heading: String,
    message: String,
    navigateUp: () -> Unit,
    actions: List<ProblemAction>,
    modifier: Modifier = Modifier,
    title: String? = null,
    subtitle: String? = null,
    attribution: String? = null,
) {
    Scaffold(
        modifier = modifier,
        topBar = { AppBar(title = title, subtitle = subtitle, navigateUp = navigateUp) },
    ) { paddingValues ->
        ProblemContent(
            message = message,
            actions = actions,
            modifier = Modifier.padding(paddingValues),
            heading = heading,
            attribution = attribution,
        )
    }
}

/**
 * Fills a screen's content, under its bars, with something that failed, such as a source that can't be reached or
 * statistics that couldn't load: Pon's disguise bursting in smoke, what failed in [heading] when the screen doesn't
 * already say it, why in [message], and whose words [message] are in [attribution] when they come from elsewhere, such
 * as a source. A window too short for the whole of Pon gets its bust. With a mouse, the message and attribution can be
 * selected and copied.
 */
@Composable
fun ProblemContent(
    message: String,
    actions: List<ProblemAction>,
    modifier: Modifier = Modifier,
    heading: String? = null,
    attribution: String? = null,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .sidesPadding(LocalContentSides.current)
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = KatariTheme.sizes.readableWidth)
                .padding(horizontal = KatariTheme.spacing.xxl, vertical = KatariTheme.spacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ProblemExplanation(
                art = { Pon(PonPose.Error, if (currentWindowLayout().isShort) PonCut.Bust else PonCut.Whole) },
                heading = heading,
                message = message,
                attribution = attribution,
                headingRole = TextRole.DetailTitle,
            )
            if (actions.isNotEmpty()) {
                // Stacked actions keep a button's width on wide screens instead of stretching across them.
                Column(
                    modifier = Modifier
                        .padding(top = KatariTheme.spacing.xxl)
                        .widthIn(max = KatariTheme.sizes.readableWidth / 2),
                    verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m),
                ) {
                    actions.forEachIndexed { index, action ->
                        ProblemActionButton(
                            action = action,
                            main = index == 0,
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (index == 0) Modifier.firstKeyLandsHere() else Modifier),
                        )
                    }
                }
            }
        }
    }
}

/**
 * A problem inside content that keeps showing, such as the next chapter failing to open under the one being read. It
 * says the same as [ProblemScreen] in a card that takes its colours from the surrounding theme. Enter takes its main
 * action.
 */
@Composable
fun ProblemCard(
    icon: ImageVector,
    heading: String,
    message: String,
    actions: List<ProblemAction>,
    modifier: Modifier = Modifier,
    attribution: String? = null,
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(KatariTheme.spacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ProblemExplanation(
                art = { ProblemIcon(icon) },
                heading = heading,
                message = message,
                attribution = attribution,
                headingRole = TextRole.SheetTitle,
            )
            if (actions.isNotEmpty()) {
                SharedButtonRow(Modifier.padding(top = KatariTheme.spacing.xl), mainFirst = true) {
                    actions.forEachIndexed { index, action ->
                        ProblemActionButton(
                            action = action,
                            main = index == 0,
                            modifier = if (index == 0) Modifier.takesOffer(action.label, action.onClick) else Modifier,
                        )
                    }
                }
            }
        }
    }
}

// A card inside content that keeps showing, such as a reader's pages, marks its problem with an icon: Pon never
// appears over content
@Composable
private fun ProblemIcon(icon: ImageVector) {
    Surface(container = SurfaceContainer.SecondaryContainer, shape = KatariTheme.shapes.full) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier
                .padding(KatariTheme.spacing.l)
                .size(KatariTheme.sizes.iconLarge),
        )
    }
}

@Composable
private fun ProblemExplanation(
    art: @Composable () -> Unit,
    heading: String?,
    message: String,
    attribution: String?,
    headingRole: TextRole,
) {
    art()
    heading?.let {
        Text(
            text = it,
            modifier = Modifier.padding(top = KatariTheme.spacing.xl),
            role = headingRole,
            textAlign = TextAlign.Center,
        )
    }
    MouseSelectableText {
        Text(
            text = message,
            modifier = Modifier.padding(top = if (heading == null) KatariTheme.spacing.xl else KatariTheme.spacing.m),
            role = TextRole.Body,
            tone = ContentTone.Secondary,
            textAlign = TextAlign.Center,
        )
    }
    attribution?.let {
        MouseSelectableText {
            Text(
                text = it,
                modifier = Modifier.padding(top = KatariTheme.spacing.m),
                role = TextRole.Caption,
                tone = ContentTone.Secondary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun ProblemActionButton(action: ProblemAction, main: Boolean, modifier: Modifier = Modifier) {
    Button(
        label = action.label,
        onClick = action.onClick,
        modifier = modifier,
        style = if (main) ButtonStyle.Filled else ButtonStyle.Tonal,
        icon = action.icon,
    )
}

@PreviewLightDark
@Composable
private fun ProblemScreenPreview() {
    ProblemScreen(
        heading = "Couldn’t open this chapter",
        message = "This chapter is locked. Unlock it on the website to read it.",
        navigateUp = {},
        actions = listOf(
            ProblemAction("WebView", {}, MaterialSymbols.Rounded.Public),
            ProblemAction("Retry", {}, MaterialSymbols.Rounded.Refresh),
        ),
        title = "Reborn as the Beast King",
        subtitle = "Chapter 41: The Northern Gate",
        attribution = "Message from Beast Novels",
    )
}

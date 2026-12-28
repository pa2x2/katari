package app.katari.entry.ui.grid

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import app.katari.entry.ui.cover.EntryCover
import app.katari.presentation.kit.button.ResumeButtonSize
import app.katari.presentation.kit.content.CoverBadges
import app.katari.presentation.kit.content.CoverLettering
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.content.coverFrame
import app.katari.presentation.kit.surface.CoverCell
import app.katari.presentation.kit.surface.MediaScrim
import app.katari.presentation.kit.surface.MediaScrimEdge
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.domain.entry.model.EntryCover as EntryCoverModel

/** Share of a compact cell's cover that the shade behind its title covers, from the bottom edge. */
private const val COVER_TITLE_SCRIM_FRACTION = 0.33f

/**
 * Layout of grid list item with title overlaying the cover, and [subtitle], such as a feed release's chapter, under it.
 * A cover drawn because the entry has none carries the title itself. Without [showsTitle] the cell is the cover alone,
 * whose [title] a screen reader still says.
 */
@Composable
fun EntryCompactGridItem(
    coverData: EntryCoverModel,
    title: String,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    showsTitle: Boolean = true,
    subtitle: String? = null,
    coverType: EntryCover = EntryCover.Book,
    coverContentScale: ContentScale = ContentScale.Crop,
    onClickContinueReading: (() -> Unit)? = null,
    continueReadingProgress: Float? = null,
    continueReadingContentDescription: StringResource = MR.strings.action_resume,
    coverAlpha: Float = 1f,
    coverReplacement: @Composable (BoxScope.() -> Unit)? = null,
    coverOverlay: @Composable (BoxScope.() -> Unit)? = null,
    coverModifier: Modifier = Modifier,
    coverBadgeStart: @Composable (RowScope.() -> Unit)? = null,
    coverBadgeEnd: @Composable (RowScope.() -> Unit)? = null,
    selectionMode: Boolean = false,
) {
    var coverDrawn by remember(coverData) { mutableStateOf(false) }
    val badgesHeight = remember { mutableIntStateOf(0) }
    CoverCell(
        title = spokenTitle(title, subtitle),
        onClick = onClick,
        modifier = modifier,
        selected = isSelected,
        onLongClick = onLongClick,
    ) {
        EntryGridCover(
            modifier = coverModifier,
            coverType = coverType,
            cover = {
                if (coverReplacement != null) {
                    coverReplacement()
                } else {
                    coverType(
                        modifier = Modifier
                            .fillMaxWidth()
                            .alpha(coverAlpha),
                        data = coverData,
                        title = title,
                        contentScale = coverContentScale,
                        lettering = CoverLettering.Title(
                            head = badgesHeight,
                            foot = EntryGridMetrics.drawnTitleFoot(
                                resumeButton = when {
                                    onClickContinueReading == null -> null
                                    showsTitle -> ResumeButtonSize.Small
                                    else -> ResumeButtonSize.Large
                                },
                                hasSubtitle = showsTitle && subtitle != null,
                            ),
                        ),
                        onSettled = { coverDrawn = it },
                    )
                }
            },
            badgesStart = coverBadgeStart,
            badgesEnd = coverBadgeEnd,
            onBadgesPlaced = { badgesHeight.intValue = it },
            content = {
                coverOverlay?.invoke(this)
                if (showsTitle) {
                    CoverTextOverlay(
                        title = title.takeUnless { coverDrawn && coverReplacement == null },
                        subtitle = subtitle,
                        trailingAction = coverTrailingAction(
                            selectionMode = selectionMode,
                            isSelected = isSelected,
                            onClickContinueReading = onClickContinueReading,
                            continueReadingProgress = continueReadingProgress,
                            continueReadingContentDescription = continueReadingContentDescription,
                            large = false,
                        ),
                    )
                } else {
                    coverTrailingAction(
                        selectionMode = selectionMode,
                        isSelected = isSelected,
                        onClickContinueReading = onClickContinueReading,
                        continueReadingProgress = continueReadingProgress,
                        continueReadingContentDescription = continueReadingContentDescription,
                        large = true,
                    )?.invoke(
                        Modifier
                            .padding(KatariTheme.spacing.s)
                            .align(Alignment.BottomEnd),
                    )
                }
            },
        )
    }
}

/** What [EntryCompactGridItem] prints over the foot of its cover. The [title] is null where the cover shows it. */
@Composable
private fun BoxScope.CoverTextOverlay(
    title: String?,
    subtitle: String?,
    trailingAction: (@Composable (Modifier) -> Unit)? = null,
) {
    if (title != null || subtitle != null) {
        MediaScrim(
            edge = MediaScrimEdge.Bottom,
            modifier = Modifier
                .coverFrame(overlay = true)
                .fillMaxHeight(COVER_TITLE_SCRIM_FRACTION)
                .fillMaxWidth()
                .align(Alignment.BottomCenter),
        ) {}
    }
    Row(
        modifier = Modifier.align(Alignment.BottomStart),
        verticalAlignment = Alignment.Bottom,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(KatariTheme.spacing.s),
        ) {
            if (title != null) GridItemTitle(title = title, tone = ContentTone.OnMedia, minLines = 1)
            if (subtitle != null) GridItemSubtitle(subtitle, tone = ContentTone.OnMedia)
        }
        trailingAction?.invoke(
            Modifier.padding(
                end = KatariTheme.spacing.s,
                bottom = KatariTheme.spacing.s,
            ),
        )
    }
}

/**
 * Layout of grid list item with title below the cover.
 */
@Composable
fun EntryComfortableGridItem(
    coverData: EntryCoverModel,
    title: String,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    titleMaxLines: Int = 2,
    subtitle: String? = null,
    coverType: EntryCover = EntryCover.Book,
    coverContentScale: ContentScale = ContentScale.Crop,
    coverAlpha: Float = 1f,
    coverReplacement: @Composable (BoxScope.() -> Unit)? = null,
    coverOverlay: @Composable (BoxScope.() -> Unit)? = null,
    coverModifier: Modifier = Modifier,
    coverBadgeStart: (@Composable RowScope.() -> Unit)? = null,
    coverBadgeEnd: (@Composable RowScope.() -> Unit)? = null,
    onClickContinueReading: (() -> Unit)? = null,
    continueReadingProgress: Float? = null,
    continueReadingContentDescription: StringResource = MR.strings.action_resume,
    selectionMode: Boolean = false,
) {
    CoverCell(
        title = spokenTitle(title, subtitle),
        onClick = onClick,
        modifier = modifier,
        selected = isSelected,
        onLongClick = onLongClick,
    ) {
        Column {
            EntryGridCover(
                modifier = coverModifier,
                coverType = coverType,
                cover = {
                    if (coverReplacement != null) {
                        coverReplacement()
                    } else {
                        coverType(
                            modifier = Modifier
                                .fillMaxWidth()
                                .alpha(coverAlpha),
                            data = coverData,
                            title = title,
                            contentScale = coverContentScale,
                        )
                    }
                },
                badgesStart = coverBadgeStart,
                badgesEnd = coverBadgeEnd,
                content = {
                    coverOverlay?.invoke(this)
                    coverTrailingAction(
                        selectionMode = selectionMode,
                        isSelected = isSelected,
                        onClickContinueReading = onClickContinueReading,
                        continueReadingProgress = continueReadingProgress,
                        continueReadingContentDescription = continueReadingContentDescription,
                        large = true,
                    )?.invoke(
                        Modifier
                            .padding(KatariTheme.spacing.s)
                            .align(Alignment.BottomEnd),
                    )
                },
            )
            GridItemTitle(
                modifier = Modifier.padding(horizontal = KatariTheme.spacing.xxs).padding(top = KatariTheme.spacing.s),
                title = title,
                minLines = 2,
                maxLines = titleMaxLines,
            )
            if (subtitle != null) {
                GridItemSubtitle(subtitle, modifier = Modifier.padding(horizontal = KatariTheme.spacing.xxs))
            }
        }
    }
}

/**
 * Common cover layout to add contents to be drawn on top of the cover.
 */
@Composable
internal fun EntryGridCover(
    modifier: Modifier = Modifier,
    coverType: EntryCover = EntryCover.Book,
    cover: @Composable BoxScope.() -> Unit = {},
    badgesStart: (@Composable RowScope.() -> Unit)? = null,
    badgesEnd: (@Composable RowScope.() -> Unit)? = null,
    onBadgesPlaced: (height: Int) -> Unit = {},
    content: @Composable (BoxScope.() -> Unit)? = null,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(coverType.ratio),
    ) {
        cover()
        content?.invoke(this)
        if (badgesStart != null || badgesEnd != null) {
            CoverBadges(
                modifier = Modifier
                    .onSizeChanged { onBadgesPlaced(it.height) }
                    .padding(KatariTheme.spacing.s),
                start = badgesStart ?: {},
                end = badgesEnd ?: {},
            )
        }
    }
}

/** What a screen reader says for a cell's title and subtitle, whose texts are hidden from it. */
@Composable
private fun spokenTitle(title: String, subtitle: String?): String =
    if (subtitle == null) title else stringResource(MR.strings.list_pair, title, subtitle)

@Composable
private fun GridItemSubtitle(subtitle: String, modifier: Modifier = Modifier, tone: ContentTone = ContentTone.Inherit) {
    Text(
        modifier = modifier.clearAndSetSemantics {},
        text = subtitle,
        role = TextRole.Supporting,
        tone = tone,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun GridItemTitle(
    title: String,
    minLines: Int,
    modifier: Modifier = Modifier,
    tone: ContentTone = ContentTone.Inherit,
    maxLines: Int = 2,
) {
    Text(
        modifier = modifier.clearAndSetSemantics {},
        text = title,
        role = TextRole.CoverTitle,
        tone = tone,
        minLines = minLines,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        wholeWords = true,
    )
}

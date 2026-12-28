package eu.kanade.tachiyomi.ui.browse.immersive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import app.katari.entry.ui.cover.EntryCover
import app.katari.presentation.kit.content.BrowseMetrics
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.content.entryCoverScale
import app.katari.presentation.kit.surface.MediaBackdrop
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.presentation.kit.window.currentWindowLayout
import coil3.compose.AsyncImage
import tachiyomi.domain.entry.model.Entry

/**
 * What a page of the feed shows until its media does, for every kind of title: the title's cover blurred across the
 * page, and above the middle, where the loading spinner turns, the cover itself with the title's name and the episode
 * or chapter shown, so a title coming up says what it is before it plays. A short window leaves the cover out.
 * A title that won't play, such as one without chapters, has no spinner to leave room for: its [actions] follow the
 * name, and the whole is centred.
 */
@Composable
internal fun EntryImmersiveComingUp(
    entry: Entry,
    chapterName: String?,
    modifier: Modifier = Modifier,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    val spacing = KatariTheme.spacing
    Box(modifier = modifier) {
        MediaBackdrop(
            modifier = Modifier.fillMaxSize(),
            image = { imageModifier ->
                AsyncImage(
                    model = entry,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = imageModifier,
                )
            },
        )
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = spacing.xl)
                    .padding(bottom = if (actions == null) spacing.xxl * 2 else KatariTheme.sizes.none),
                verticalArrangement = Arrangement.spacedBy(
                    spacing.s,
                    if (actions == null) Alignment.Bottom else Alignment.CenterVertically,
                ),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (!currentWindowLayout().isShort) {
                    EntryCover.Book(
                        data = entry,
                        title = entry.title,
                        modifier = Modifier
                            .padding(bottom = spacing.m)
                            .width(BrowseMetrics.immersiveLoadingCoverWidth * entryCoverScale()),
                        raised = true,
                    )
                }
                Text(
                    text = entry.title,
                    role = TextRole.SectionTitle,
                    tone = ContentTone.OnMedia,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                chapterName?.let { name ->
                    Text(
                        text = name,
                        role = TextRole.Supporting,
                        tone = ContentTone.OnMediaVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                actions?.let {
                    Row(
                        modifier = Modifier.padding(top = spacing.m),
                        horizontalArrangement = Arrangement.spacedBy(spacing.s),
                        verticalAlignment = Alignment.CenterVertically,
                        content = it,
                    )
                }
            }
            if (actions == null) Spacer(modifier = Modifier.weight(1f))
        }
    }
}

package app.katari.tools.uikitgallery.stories

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import app.katari.presentation.kit.button.ResumeButton
import app.katari.presentation.kit.button.ResumeButtonSize
import app.katari.presentation.kit.content.BadgeTone
import app.katari.presentation.kit.content.SpineBadge
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.control.SelectionMark
import app.katari.presentation.kit.layout.ShelfBooks
import app.katari.presentation.kit.layout.ShelfGrid
import app.katari.presentation.kit.layout.plus
import app.katari.presentation.kit.layout.rememberCoverSizing
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.surface.BlankSpine
import app.katari.presentation.kit.surface.BookSpine
import app.katari.presentation.kit.surface.ShelfBook
import app.katari.presentation.kit.surface.SpineCover
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.tools.uikitgallery.story.window
import tachiyomi.domain.library.model.CoverSize

internal val ShelfStories = listOf(
    window("shelf", "Books on shelves", "ShelfGrid", "ShelfBook", "BookSpine", "BlankSpine", "SpineBadge") {
        Shelves(CoverSize.Medium)
    },
    window("shelf-small", "The smallest books", "ShelfGrid") { Shelves(CoverSize.ExtraSmall) },
    window("shelf-large", "Large books", "ShelfGrid") { Shelves(CoverSize.Large) },
)

@Composable
private fun Shelves(size: CoverSize) {
    Scaffold(topBar = { AppBar("Library") }) { padding ->
        ShelfGrid(
            sizing = rememberCoverSizing(size) {},
            contentPadding = padding + PaddingValues(KatariTheme.spacing.s),
        ) {
            heading("Counts, one picked, then with something to resume")
            items(COUNTS.size, contentType = { ShelfBooks }) { index ->
                Book(SHELF_TITLES[index], index, selected = index == 2, count = COUNTS[index])
            }
            items(SHELF_TITLES.size, contentType = { ShelfBooks }) { index ->
                Book(
                    title = SHELF_TITLES[index],
                    seed = index,
                    count = COUNTS.getOrNull(index),
                    resumes = true,
                    progress = 0.35f.takeIf { index % 2 == 0 },
                )
            }
            heading("Without a picture, then with one still to come")
            items(SHELF_TITLES.size, contentType = { ShelfBooks }) { index ->
                Book(SHELF_TITLES[index], index, cover = SpineCover.Plain)
            }
            items(2, contentType = { ShelfBooks }) { index ->
                Book(SHELF_TITLES[index], index, cover = SpineCover.Loading)
            }
            heading("In the library already, then more on its way")
            items(SHELF_TITLES.size, contentType = { ShelfBooks }) { index ->
                Book(SHELF_TITLES[index], index, faded = index % 2 == 0)
            }
            items(4, contentType = { ShelfBooks }) { index -> BlankSpine(index) }
        }
    }
}

private fun LazyGridScope.heading(text: String) {
    item(span = { GridItemSpan(maxLineSpan) }) { Text(text, role = TextRole.GroupLabel) }
}

@Composable
private fun Book(
    title: String,
    seed: Int,
    selected: Boolean = false,
    faded: Boolean = false,
    cover: SpineCover = SpineCover.Picture,
    count: String? = null,
    resumes: Boolean = false,
    progress: Float? = null,
) {
    ShelfBook(title, {}, selected = selected) {
        BookSpine(
            title = title,
            cover = cover,
            faded = faded,
            foot = when {
                selected -> ({ SelectionMark(selected = true) })
                count != null -> (
                    {
                        SpineBadge(count, count, tone = if (seed % 2 == 0) BadgeTone.Primary else BadgeTone.Secondary)
                    }
                    )
                else -> null
            },
            action = if (resumes) {
                { ResumeButton(ResumeButtonSize.Small, {}, "Resume", progress = progress) }
            } else {
                null
            },
        ) { filter ->
            if (cover == SpineCover.Picture) {
                Image(
                    bitmap = rememberSamplePicture(seed),
                    contentDescription = null,
                    modifier = Modifier.matchParentSize(),
                    alignment = Alignment.CenterStart,
                    contentScale = ContentScale.Crop,
                    colorFilter = filter,
                )
            }
        }
    }
}

private val SHELF_TITLES = listOf(
    "Alice's Adventures in Wonderland",
    "Sintel",
    "Pride and Prejudice",
    "羅生門",
    "The Life and Strange Surprizing Adventures of Robinson Crusoe",
    "Re:ゼロから始める異世界生活「第一章」",
    "ألف ليلة وليلة",
    "Donaudampfschifffahrtsgesellschaft",
    "If",
    "나 혼자만 레벨업",
    "SPY×FAMILY",
)
private val COUNTS = listOf("3", "12", "7", "1135", "1123.5", "22–24")

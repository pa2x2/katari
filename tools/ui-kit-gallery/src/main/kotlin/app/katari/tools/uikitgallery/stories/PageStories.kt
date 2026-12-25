package app.katari.tools.uikitgallery.stories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asSkiaBitmap
import app.katari.presentation.kit.content.PagePaper
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.content.ZoomableImage
import app.katari.presentation.kit.layout.PageSpread
import app.katari.presentation.kit.layout.PageStrip
import app.katari.presentation.kit.layout.ReadingColumn
import app.katari.presentation.kit.pager.BookPager
import app.katari.presentation.kit.pager.HorizontalPager
import app.katari.presentation.kit.pager.PageBinding
import app.katari.presentation.kit.pager.VerticalPager
import app.katari.presentation.kit.pager.pageLeaf
import app.katari.presentation.kit.pager.rememberPageTurnState
import app.katari.presentation.kit.surface.Surface
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.surface.background
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.ReadingPalette
import app.katari.presentation.kit.theme.ReadingPaletteTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.tools.uikitgallery.story.Specimen
import app.katari.tools.uikitgallery.story.specimens
import app.katari.tools.uikitgallery.story.window

internal val PageStories = listOf(
    specimens("pagers", "Pagers", "HorizontalPager", "VerticalPager") {
        Specimen("HorizontalPager, on its second page") {
            HorizontalPager(rememberPagerState(1) { PAGES }, Modifier.aspectRatio(LANDSCAPE)) { SampleArt(it) }
        }
        Specimen("VerticalPager, on its second page") {
            VerticalPager(rememberPagerState(1) { PAGES }, Modifier.aspectRatio(LANDSCAPE)) { SampleArt(it) }
        }
    },
    window("book-pager", "BookPager, to turn by dragging a page", "BookPager", "PagePaper") {
        val pager = rememberPagerState(1) { PAGES }
        PagePaper(Modifier.background(SurfaceContainer.Background)) {
            BookPager(
                rememberPageTurnState(pager),
                leaves = true,
                binding = PageBinding.Left,
                spread = false,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                Column(
                    Modifier.fillMaxSize().padding(KatariTheme.spacing.xl).pageLeaf(),
                    Arrangement.spacedBy(KatariTheme.spacing.l),
                ) {
                    Text("Chapter ${page + 1}", role = TextRole.ScreenTitle)
                    Text(SAMPLE_PARAGRAPH, role = TextRole.Body)
                }
            }
        }
    },
    window("page-spread", "Two pages side by side", "PageSpread") {
        PageSpread(Modifier.fillMaxSize()) {
            Pages(left = { SamplePage(1) }, right = { SamplePage(2) })
        }
    },
    window("page-strip", "Pages one under another", "PageStrip") {
        PageStrip(rememberLazyListState(), maxWidth = KatariTheme.sizes.readableWidth, Modifier.fillMaxSize()) {
            items(PAGES) { SampleArt(it, Modifier.aspectRatio(COMIC_PAGE)) }
        }
    },
    window("reading-column", "A book's text in its own colours", "ReadingColumn", "ReadingPaletteTheme") {
        ReadingPaletteTheme(ReadingPalette.Paper) {
            Surface(Modifier.fillMaxSize(), container = SurfaceContainer.Background) {
                ReadingColumn(
                    rememberLazyListState(),
                    KatariTheme.sizes.readableWidth,
                    Modifier.padding(KatariTheme.spacing.l),
                ) {
                    item { Text("Chapter one", role = TextRole.ScreenTitle) }
                    items(PAGES) {
                        Text(
                            SAMPLE_PARAGRAPH,
                            Modifier.padding(top = KatariTheme.spacing.l),
                            role = TextRole.Body,
                        )
                    }
                }
            }
        }
    },
    window("zoomable-image", "ZoomableImage", "ZoomableImage") {
        val picture = rememberSamplePicture()
        ZoomableImage(remember(picture) { picture.asSkiaBitmap() }, {})
    },
)

@Composable
private fun SamplePage(number: Int) {
    Column(
        Modifier.fillMaxSize().padding(KatariTheme.spacing.l),
        Arrangement.spacedBy(KatariTheme.spacing.m),
    ) {
        Text("Page $number", role = TextRole.SectionTitle)
        Text(SAMPLE_PARAGRAPH, role = TextRole.Body)
    }
}

private const val PAGES = 6
private const val LANDSCAPE = 16f / 9f
private const val COMIC_PAGE = 0.7f
private const val SAMPLE_PARAGRAPH =
    "The rain had stopped before the last train left, and the platform kept only the light of the clock and one " +
        "umbrella nobody had come back for."

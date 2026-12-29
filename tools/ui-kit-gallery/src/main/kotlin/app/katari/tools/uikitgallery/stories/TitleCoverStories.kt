package app.katari.tools.uikitgallery.stories

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import app.katari.presentation.kit.content.CoverFrame
import app.katari.presentation.kit.content.CoverLettering
import app.katari.presentation.kit.content.coverFrame
import app.katari.presentation.kit.content.rememberTitleCover
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.tools.uikitgallery.story.Specimen
import app.katari.tools.uikitgallery.story.specimens

private val TITLES = listOf(
    "Twenty Years After",
    "The Life and Strange Surprizing Adventures of Robinson Crusoe, of York, Mariner: Who lived Eight and Twenty Years",
    "Donaudampfschifffahrtsgesellschaft",
    "If",
    "吾輩は猫である",
    "ألف ليلة وليلة",
    "[Oshi no Ko]",
    "Frankenstein; or, The Modern Prometheus",
    "20,000 Leagues Under the Seas",
)

internal val TitleCoverStories = listOf(
    specimens("title-covers", "Covers drawn from a title", "rememberTitleCover") {
        Specimen("The whole title: short, long, one long word, two letters, other scripts") {
            TITLES.chunked(3).forEach { titles ->
                Covers {
                    titles.forEach { TitleCover(it, Modifier.weight(1f), CoverLettering.Title()) }
                }
            }
        }
        Specimen("Clear of two lines of badges above and a button below; wide") {
            val badges = with(LocalDensity.current) { (KatariTheme.sizes.touchTarget * 1.25f).roundToPx() }
            val lettering = CoverLettering.Title(
                foot = KatariTheme.sizes.touchTarget,
                head = remember(badges) { mutableIntStateOf(badges) },
            )
            Covers { TITLES.take(3).forEach { TitleCover(it, Modifier.weight(1f), lettering) } }
            Covers {
                TITLES.take(2).forEach { TitleCover(it, Modifier.weight(1f), CoverLettering.Title(), WIDE) }
            }
        }
        Specimen("Its first letter, and in a row, where it is too small for more") {
            Covers {
                listOf(TITLES[0], TITLES[4], TITLES[6]).forEach {
                    TitleCover(it, Modifier.weight(1f), CoverLettering.Initial)
                }
            }
            Covers {
                TITLES.forEach {
                    TitleCover(
                        it,
                        Modifier.weight(1f, fill = false).width(KatariTheme.sizes.touchTarget),
                        CoverLettering.Title(),
                        frame = CoverFrame.Thumbnail,
                    )
                }
            }
        }
    },
)

@Composable
private fun Covers(content: @Composable RowScope.() -> Unit) = Row(
    modifier = Modifier.padding(bottom = KatariTheme.spacing.s),
    horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
    verticalAlignment = Alignment.CenterVertically,
    content = content,
)

@Composable
internal fun TitleCover(
    title: String,
    modifier: Modifier,
    lettering: CoverLettering,
    ratio: Float = BOOK,
    frame: CoverFrame = CoverFrame.Cover,
) = Image(rememberTitleCover(title, lettering), null, modifier.aspectRatio(ratio).coverFrame(frame))

private const val BOOK = 2f / 3f
private const val WIDE = 16f / 9f

package app.katari.tools.uikitgallery.stories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import app.katari.presentation.kit.button.ResumeButton
import app.katari.presentation.kit.button.ResumeButtonSize
import app.katari.presentation.kit.content.coverFrame
import app.katari.presentation.kit.surface.CoverBinding
import app.katari.presentation.kit.surface.CoverCell
import app.katari.presentation.kit.surface.CoverInside
import app.katari.presentation.kit.surface.OpeningCover
import app.katari.presentation.kit.surface.rememberCoverRest
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.tools.uikitgallery.story.SideBySide
import app.katari.tools.uikitgallery.story.Specimen
import app.katari.tools.uikitgallery.story.specimens

internal val OpeningCoverStories = listOf(
    specimens("opening-covers", "Covers that open", "OpeningCover", "rememberCoverRest") {
        Specimen("A book part read, a manga read right to left, a film") {
            SideBySide {
                OpenCover(1, CoverInside("Ch. 14", "48 unread", 0.7f, CoverBinding.Left))
                OpenCover(2, CoverInside("第4話", "12 unread", 0.2f, CoverBinding.Right))
                OpenCover(3, CoverInside("9 min left", "Resume", 0.9f, CoverBinding.None))
            }
        }
        Specimen("With the resume button; a film nearly at its start") {
            SideBySide {
                OpenCover(1, CoverInside("Ch. 14", "48 unread", 0.7f, CoverBinding.Left), resumes = true)
                OpenCover(2, CoverInside("Ch. 4", "12 unread", 0.2f, CoverBinding.Right), resumes = true)
                OpenCover(3, CoverInside("128 min left", "Resume", 0.01f, CoverBinding.None), resumes = true)
            }
        }
        Specimen("A long number, a chapter's name, finished, never opened") {
            SideBySide {
                OpenCover(4, CoverInside("Ch. 1123.5", "955 unread", 0.6f, CoverBinding.Left))
                OpenCover(
                    seed = 5,
                    inside = CoverInside(
                        "Prologue: How the Stranger Came to the House by the Sea and What Was Said There",
                        "3 unread",
                        0.4f,
                        CoverBinding.Left,
                    ),
                )
                OpenCover(1, CoverInside("Done", "16 chapters", 1f, CoverBinding.Left))
                OpenCover(2, CoverInside("Ch. 1", "Not started", 0f, CoverBinding.Left))
            }
        }
        Specimen("One that fades, a wide one, large, small and too narrow for a page") {
            SideBySide {
                OpenCover(3, CoverInside("Ch. 14", "48 unread", 0.7f, CoverBinding.Left), alpha = 0.34f)
                OpenCover(
                    4,
                    CoverInside("Ep. 37", "2 unwatched", 0.9f, CoverBinding.None),
                    width = 200,
                    ratio = 16f / 9,
                )
                OpenCover(1, CoverInside("Ch. 14", "48 unread", 0.7f, CoverBinding.Left), width = 220)
                OpenCover(5, CoverInside("Ch. 1123.5", "955 unread", 0.7f, CoverBinding.Left), width = 102)
                OpenCover(2, CoverInside("Ch. 14", "48 unread", 0.7f, CoverBinding.Left), width = 88)
            }
        }
        Specimen("Rest the pointer on it") {
            CoverCell("Frieren", {}, Modifier.width(KatariTheme.sizes.artworkLarge * 2)) {
                val rest = rememberCoverRest { CoverInside("Ch. 14", "48 unread", 0.7f, CoverBinding.Left) }
                OpeningCover(rest.inside, Modifier.fillMaxWidth().aspectRatio(2f / 3f).then(rest.modifier)) {
                    SampleCover(1)
                }
            }
        }
    },
)

@Composable
private fun OpenCover(
    seed: Int,
    inside: CoverInside,
    width: Int = 140,
    ratio: Float = 2f / 3f,
    alpha: Float = 1f,
    resumes: Boolean = false,
) {
    CoverCell(inside.lead, {}, Modifier.width(width.dp)) {
        OpeningCover(
            inside = inside,
            modifier = Modifier.fillMaxWidth().aspectRatio(ratio),
            over = {
                if (resumes) {
                    ResumeButton(
                        size = ResumeButtonSize.Large,
                        onClick = {},
                        contentDescription = "Resume",
                        modifier = Modifier.align(Alignment.BottomEnd).padding(KatariTheme.spacing.s),
                    )
                }
            },
            overWidth = if (resumes) ResumeButtonSize.Large.button else 0.dp,
        ) {
            SampleArt(seed, Modifier.alpha(alpha).coverFrame())
        }
    }
}

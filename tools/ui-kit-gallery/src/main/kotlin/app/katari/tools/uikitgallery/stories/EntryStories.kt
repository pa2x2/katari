package app.katari.tools.uikitgallery.stories

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.MenuBook
import app.katari.icons.materialsymbols.rounded.Close
import app.katari.icons.materialsymbols.rounded.Download
import app.katari.icons.materialsymbols.rounded.Refresh
import app.katari.icons.materialsymbols.rounded.Translate
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.content.CoverBacking
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.LibraryMetrics
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.content.coverFrame
import app.katari.presentation.kit.content.rememberArtworkPlaceholder
import app.katari.presentation.kit.feedback.ProblemAction
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.list.ChapterCopies
import app.katari.presentation.kit.list.ChapterLock
import app.katari.presentation.kit.list.ChapterMarks
import app.katari.presentation.kit.list.ChapterPreview
import app.katari.presentation.kit.list.ChapterRow
import app.katari.presentation.kit.list.ChapterState
import app.katari.presentation.kit.list.ChapterStateLabels
import app.katari.presentation.kit.list.ChapterWorkFailureMenu
import app.katari.presentation.kit.list.ChapterWorkMark
import app.katari.presentation.kit.list.ChapterWorkMarkState
import app.katari.presentation.kit.list.CoverRow
import app.katari.presentation.kit.list.CoverRowSlot
import app.katari.presentation.kit.list.DetailLine
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.RowGroupItem
import app.katari.presentation.kit.list.RowGroupPosition
import app.katari.presentation.kit.list.chapterTitle
import app.katari.presentation.kit.list.coverChoiceItems
import app.katari.presentation.kit.sheet.Sheet
import app.katari.presentation.kit.sheet.SheetHeader
import app.katari.presentation.kit.surface.CoverCell
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.tools.uikitgallery.story.Specimen
import app.katari.tools.uikitgallery.story.specimens
import app.katari.tools.uikitgallery.story.window

private const val LONG_TITLE =
    "Chapter II: The Internal Prosperity in the Age of the Antonines, and How It Came to Its End, Part II"

internal val EntryStories = listOf(
    specimens(
        "chapter-rows",
        "Chapter rows",
        "ChapterRow",
        "ChapterMarks",
        "chapterTitle",
        "ChapterWorkMarks",
        "ChapterPreview",
    ) {
        Specimen("Unread, bookmarked, started, selected; the number under a title without it", bleeds = true) {
            RowGroup {
                row {
                    ChapterRow("The Dragon's Homecoming", false, false, {
                    }, number = "128", date = "Today", scanlator = "Evening Star")
                }
                row {
                    ChapterRow("Chapter 126", false, true, {
                    }, date = "7/12/2026", progress = "Page 12", progressFraction = 0.4f)
                }
                row { ChapterRow("Chapter 125", false, false, {}, date = "30/11/2026", selected = true) }
                row {
                    ChapterRow(
                        "Chapter 124",
                        false,
                        false,
                        {},
                        date = "23/11/2026",
                        workMarks = ChapterWorkMarkState.entries.map {
                            ChapterWorkMark(
                                MaterialSymbols.Rounded.Translate,
                                it,
                                it.name,
                                progress = "7/24".takeIf { _ -> it == ChapterWorkMarkState.Working },
                                failure = ChapterWorkFailureMenu(
                                    "Failed after page 6 of 18 · Couldn't reach translate.example.org",
                                    listOf(
                                        ProblemAction("Retry", {}, MaterialSymbols.Rounded.Refresh),
                                        ProblemAction("Cancel translation", {}, MaterialSymbols.Rounded.Close),
                                    ),
                                ).takeIf { _ -> it == ChapterWorkMarkState.Failed },
                            )
                        },
                        trailing = { IconButton(MaterialSymbols.Rounded.Download, "Download", {}) },
                    )
                }
                row {
                    ChapterRow("Chapter 123", false, false, {}, date = "16/11/2026", copies = ChapterCopies(2, true) {})
                }
                row {
                    ChapterRow("Chapter 123", false, false, {
                    }, date = "17/11/2026", origin = "Another source", depth = 1)
                }
                row { ChapterRow("Chapter 122, off", false, false, {}, date = "9/11/2026", enabled = false) }
            }
        }
        Specimen("New, started, then read, with and without a still or bookmark", bleeds = true) {
            ReadRowGroup(
                false to { ChapterRow("Chapter 130", false, false, {}, date = "Today") },
                false to { ChapterRow("Chapter 129", false, false, {}, date = "Yesterday", progress = "Page 12") },
                true to {
                    ChapterRow("The Quiet Harbour", true, false, {
                    }, number = "128", date = "14/12/2026", scanlator = "Evening Star")
                },
                true to { ChapterRow("Chapter 127", true, true, {}, date = "7/12/2026", hasMusic = true) },
                true to {
                    ChapterRow(
                        "Episode 3", true, false, {}, date = "8/12/2026", duration = "24 min", kind = "Recap",
                        summary = "A long journey north begins, and with it a story about what the hero left behind.",
                        preview = { SampleArt(2, it) },
                    )
                },
                true to { ChapterRow("Chapter 125, selected", true, false, {}, date = "30/11/2026", selected = true) },
                false to { ChapterRow("Chapter 124", false, false, {}, date = "23/11/2026") },
            )
        }
        Specimen("Locked, opening on a date, with a note, music and a language", bleeds = true) {
            RowGroup {
                row {
                    ChapterRow(
                        "Chapter 131",
                        false,
                        false,
                        {},
                        date = "Today",
                        lock = ChapterLock("Locked", scheduled = false),
                        note = "3 coins, or free with a pass",
                    )
                }
                row {
                    ChapterRow(
                        "The Road South",
                        false,
                        false,
                        {},
                        number = "1130.5",
                        date = "Yesterday",
                        lock = ChapterLock("Unlocks in 9 days", scheduled = true),
                    )
                }
                row { ChapterRow("Chapter 129", false, false, {}, date = "14/12/2026", hasMusic = true) }
                row { ChapterRow("O Farol", false, false, {}, number = "129", date = "15/12/2026", language = "pt-BR") }
            }
        }
        Specimen("A table of contents' whole titles", bleeds = true) {
            RowGroup {
                row { ChapterRow(LONG_TITLE, false, true, {}, scanlator = "Evening Star", wholeTitle = true) }
                row { ChapterRow("$LONG_TITLE, continued", null, false, {}, depth = 1, wholeTitle = true) }
            }
        }
        Specimen("Stills of another shape than most of the list's", bleeds = true) {
            RowGroup {
                listOf(1f, 2f, null).forEachIndexed { index, shape ->
                    row {
                        ChapterRow(
                            "Chapter ${index + 1}",
                            false,
                            false,
                            {},
                            date = "8/12/2026",
                            preview = { SampleArt(index, it) },
                            previewAspectRatio = shape,
                            previewSlotAspectRatio = 1f,
                        )
                    }
                }
            }
        }
        Specimen("Episodes with stills", bleeds = true) {
            RowGroup {
                row {
                    ChapterRow(
                        "The Land Where Souls Rest", false, false, {
                        }, number = "4", date = "Yesterday", duration = "24 min",
                        progress = "11 min left", progressFraction = 0.55f, preview = {
                            SampleArt(1, it)
                        }, onPreviewClick = {},
                    )
                }
            }
        }
        Specimen("ChapterPreview with the entry's cover") {
            Box(Modifier.width(LibraryMetrics.rowStill.width)) {
                ChapterPreview({ SampleArt(3, it) }, onClick = {}, cover = { SampleCover(4, it) })
            }
        }
    },
    specimens("cover-rows", "Cover rows", "CoverRow", "DetailLine", "coverChoiceItems") {
        Specimen("Unread, then read", bleeds = true) {
            ReadRowGroup(
                false to { SampleCoverRow(5) },
                true to { SampleCoverRow(5, read = true) },
                true to { SampleCoverRow(6, slot = CoverRowSlot.Still, read = true) },
            )
        }
        Specimen("Book, wide and still slots; a row continuing the one above; selected", bleeds = true) {
            RowGroup {
                row { SampleCoverRow(1) }
                row { SampleCoverRow(1, covered = false) }
                row { SampleCoverRow(2, slot = CoverRowSlot.Wide) }
                row { SampleCoverRow(3, slot = CoverRowSlot.Still) }
                row { SampleCoverRow(4, selected = true) }
            }
        }
    },
    window("cover-choices", "Covers to choose between", "coverChoiceItems") {
        Sheet({}) {
            Column {
                SheetHeader("Move to")
                RowList {
                    coverChoiceItems(
                        items = listOf("Frieren", "Frieren: Beyond Journey's End", "Sousou no Frieren"),
                        selected = { it == "Frieren" },
                        onClick = {},
                        cover = { SampleArt(it.length) },
                        trailing = { IconButton(MaterialSymbols.Rounded.Download, "Download", {}) },
                    ) { title ->
                        Text(title, role = TextRole.ItemTitle)
                        Text("142 chapters", role = TextRole.Supporting)
                    }
                }
            }
        }
    },
    specimens("cover-cells", "Cover grid cells", "CoverCell", "Modifier.coverFrame", "rememberArtworkPlaceholder") {
        Specimen("rememberArtworkPlaceholder") {
            Image(rememberArtworkPlaceholder(), null, Modifier.size(KatariTheme.sizes.artworkLarge))
        }
        Specimen("Plain, selected; a cover still loading, one that has none") {
            Row(horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s)) {
                CoverCell("Frieren", {}, Modifier.weight(1f)) { SampleCell(1, "Frieren") }
                CoverCell("A long title", {}, Modifier.weight(1f), selected = true) {
                    SampleCell(2, "A title long enough to need two lines or more")
                }
                CoverCell("No cover yet", {}, Modifier.weight(1f)) {
                    Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f).coverFrame(backing = CoverBacking.Placeholder))
                }
                CoverCell("No cover yet", {}, Modifier.weight(1f)) {
                    Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f).coverFrame(backing = CoverBacking.Empty))
                }
            }
        }
    },
)

@Composable
private fun SampleCell(seed: Int, title: String) {
    Column {
        SampleCover(seed)
        Text(
            title,
            Modifier.padding(KatariTheme.spacing.xs),
            role = TextRole.CoverTitle,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Rows as one card, each with whether it is read, which the card's slices show too. */
@Composable
private fun ReadRowGroup(vararg rows: Pair<Boolean, @Composable () -> Unit>) {
    Column {
        rows.forEachIndexed { index, (read, row) ->
            RowGroupItem(RowGroupPosition.of(index, rows.size), done = read, content = row)
        }
    }
}

@Composable
private fun SampleCoverRow(
    seed: Int,
    covered: Boolean = true,
    slot: CoverRowSlot = CoverRowSlot.Book,
    selected: Boolean = false,
    read: Boolean = false,
) {
    val tone = if (read) ContentTone.Done else ContentTone.Inherit
    CoverRow(
        cover = if (covered) ({ if (slot == CoverRowSlot.Still) SampleArt(seed) else SampleCover(seed) }) else null,
        coverSlot = slot,
        selected = selected,
        done = read,
        onClick = {},
        trailing = { IconButton(MaterialSymbols.Rounded.Download, "Download", {}) },
    ) {
        if (covered) {
            Text(
                chapterTitle("The Apothecary Diaries", read, TextRole.ItemTitle),
                role = TextRole.ItemTitle,
                tone = tone,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        val state = ChapterState(read, started = true, bookmark = false, ChapterStateLabels.reading)
        DetailLine("Vol. 9 · Chapter 71 – Honey, and what the blue roses hid", tone = tone, state = state, leading = {
            Icon(MaterialSymbols.AutoMirroredRounded.MenuBook, null, Modifier.size(KatariTheme.sizes.iconSmall))
            ChapterMarks(state)
        }, trailing = { Text("• 40%", role = TextRole.Supporting) })
    }
}

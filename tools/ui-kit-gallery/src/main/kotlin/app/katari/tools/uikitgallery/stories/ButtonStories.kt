package app.katari.tools.uikitgallery.stories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.CompareArrows
import app.katari.icons.materialsymbols.automirroredrounded.FormatListBulleted
import app.katari.icons.materialsymbols.rounded.AccountCircle
import app.katari.icons.materialsymbols.rounded.Add
import app.katari.icons.materialsymbols.rounded.ArrowDownward
import app.katari.icons.materialsymbols.rounded.ArrowDropDown
import app.katari.icons.materialsymbols.rounded.ArrowUpward
import app.katari.icons.materialsymbols.rounded.AutoAwesome
import app.katari.icons.materialsymbols.rounded.Bookmark
import app.katari.icons.materialsymbols.rounded.ContentCopy
import app.katari.icons.materialsymbols.rounded.Crop
import app.katari.icons.materialsymbols.rounded.Devices
import app.katari.icons.materialsymbols.rounded.FilterList
import app.katari.icons.materialsymbols.rounded.FormatBold
import app.katari.icons.materialsymbols.rounded.FormatItalic
import app.katari.icons.materialsymbols.rounded.History
import app.katari.icons.materialsymbols.rounded.LiveTv
import app.katari.icons.materialsymbols.rounded.Photo
import app.katari.icons.materialsymbols.rounded.Public
import app.katari.icons.materialsymbols.rounded.QrCode2
import app.katari.icons.materialsymbols.rounded.Save
import app.katari.icons.materialsymbols.rounded.Settings
import app.katari.icons.materialsymbols.rounded.SettingsBackupRestore
import app.katari.icons.materialsymbols.rounded.Share
import app.katari.icons.materialsymbols.rounded.Sync
import app.katari.icons.materialsymbols.rounded.Translate
import app.katari.icons.materialsymbols.roundedfilled.Bookmark
import app.katari.icons.materialsymbols.roundedfilled.Favorite
import app.katari.icons.materialsymbols.roundedfilled.PlayArrow
import app.katari.presentation.kit.button.ActionButton
import app.katari.presentation.kit.button.ActionButtonRow
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonBadge
import app.katari.presentation.kit.button.ButtonGroupDivider
import app.katari.presentation.kit.button.ButtonSize
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.button.ContentButton
import app.katari.presentation.kit.button.DownloadFailureTexts
import app.katari.presentation.kit.button.DownloadIndicator
import app.katari.presentation.kit.button.DownloadIndicatorState
import app.katari.presentation.kit.button.DownloadedShare
import app.katari.presentation.kit.button.FloatingActionButton
import app.katari.presentation.kit.button.FloatingControl
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.button.IconButtonSize
import app.katari.presentation.kit.button.IconButtonStyle
import app.katari.presentation.kit.button.IconToggleButton
import app.katari.presentation.kit.button.InlineIconButton
import app.katari.presentation.kit.button.PageAction
import app.katari.presentation.kit.button.PageActions
import app.katari.presentation.kit.button.ResumeButton
import app.katari.presentation.kit.button.ResumeButtonSize
import app.katari.presentation.kit.button.SmallFloatingActionButton
import app.katari.presentation.kit.button.StackedActionButton
import app.katari.presentation.kit.chip.AssistChip
import app.katari.presentation.kit.chip.ChipRow
import app.katari.presentation.kit.chip.FilterChip
import app.katari.presentation.kit.chip.FloatingChip
import app.katari.presentation.kit.chip.FloatingNote
import app.katari.presentation.kit.chip.InputChip
import app.katari.presentation.kit.chip.SuggestionChip
import app.katari.presentation.kit.chip.TriStateChip
import app.katari.presentation.kit.content.Spin
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.list.ChipsRow
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.refresh.RefreshButton
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.tools.uikitgallery.story.SideBySide
import app.katari.tools.uikitgallery.story.Specimen
import app.katari.tools.uikitgallery.story.specimens
import tachiyomi.core.common.preference.TriState

private const val LONG_LABEL = "Benachrichtigungseinstellungen wiederherstellen"

internal val ButtonStories = listOf(
    specimens("button-styles", "Button", "Button") {
        listOf(ButtonSize.Default, ButtonSize.Small).forEach { size ->
            ButtonStyle.entries.forEach { style ->
                Specimen("$style, $size") {
                    SideBySide {
                        Button("Restore", {}, style = style, size = size)
                        Button("Add", {}, style = style, size = size, icon = MaterialSymbols.Rounded.Add)
                        Button("Off", {}, style = style, size = size, enabled = false)
                        Button("Delete", {}, style = style, size = size, destructive = true)
                        Button("Saving", {}, style = style, size = size, loading = true)
                    }
                }
            }
        }
        Specimen("A label longer than its room") {
            Row(horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s)) {
                Button(LONG_LABEL, {}, Modifier.weight(1f), icon = MaterialSymbols.Rounded.SettingsBackupRestore)
                Button(LONG_LABEL, {}, Modifier.weight(1f), style = ButtonStyle.Outlined, labelFromContent = true)
            }
        }
    },
    specimens(
        "icon-buttons",
        "Icon buttons",
        "IconButton",
        "IconToggleButton",
        "InlineIconButton",
        "ButtonGroupDivider",
    ) {
        IconButtonStyle.entries.forEach { style ->
            Specimen("$style: standard, large, off, counted, new, at work") {
                SideBySide {
                    IconButton(MaterialSymbols.Rounded.FilterList, "Filter", {}, style = style)
                    IconButton(MaterialSymbols.Rounded.FilterList, "Filter", {
                    }, style = style, size = IconButtonSize.Large)
                    IconButton(MaterialSymbols.Rounded.FilterList, "Filter", {}, style = style, enabled = false)
                    IconButton(MaterialSymbols.Rounded.FilterList, "Filter", {
                    }, style = style, badge = ButtonBadge.Count(3))
                    IconButton(MaterialSymbols.Rounded.Settings, "Settings", {
                    }, style = style, badge = ButtonBadge.New("New"))
                    IconButton(MaterialSymbols.Rounded.Sync, "Sync", {}, style = style, spin = Spin.Clockwise)
                }
            }
        }
        Specimen("IconToggleButton: off, on, filled off, filled on, disabled") {
            SideBySide {
                IconToggleButton(MaterialSymbols.Rounded.Bookmark, "Bookmark", false, {})
                IconToggleButton(MaterialSymbols.Rounded.Bookmark, "Bookmark", true, {
                }, checkedIcon = MaterialSymbols.RoundedFilled.Bookmark)
                IconToggleButton(MaterialSymbols.Rounded.FormatBold, "Bold", false, {}, filled = true)
                IconToggleButton(MaterialSymbols.Rounded.FormatBold, "Bold", true, {}, filled = true)
                IconToggleButton(MaterialSymbols.Rounded.FormatBold, "Bold", true, {}, filled = true, enabled = false)
            }
        }
        Specimen("ButtonGroupDivider") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(MaterialSymbols.Rounded.FormatBold, "Bold", {})
                IconButton(MaterialSymbols.Rounded.FormatItalic, "Italic", {})
                ButtonGroupDivider()
                IconButton(MaterialSymbols.AutoMirroredRounded.FormatListBulleted, "List", {})
            }
        }
        Specimen("InlineIconButton in a line of text") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Keep screen on", role = TextRole.ItemTitle)
                InlineIconButton(MaterialSymbols.Rounded.Sync, "Synced", TextRole.ItemTitle, {})
            }
        }
    },
    specimens(
        "action-buttons",
        "Action buttons",
        "ActionButtonRow",
        "ActionButton",
        "StackedActionButton",
        "ContentButton",
        "PageActions",
        "RefreshButton",
    ) {
        Specimen("ActionButtonRow") {
            ActionButtonRow {
                ActionButton("In library", MaterialSymbols.RoundedFilled.Favorite, {}, tone = ContentTone.Primary)
                ActionButton("Web view", MaterialSymbols.Rounded.Public, {})
                ActionButton("Migrate", MaterialSymbols.AutoMirroredRounded.CompareArrows, {})
                ActionButton("Share", MaterialSymbols.Rounded.Share, {})
            }
        }
        Specimen("StackedActionButton, equal shares") {
            Row {
                StackedActionButton("Set as cover", MaterialSymbols.Rounded.Photo, {}, Modifier.weight(1f))
                StackedActionButton("Copy to clipboard", MaterialSymbols.Rounded.ContentCopy, {}, Modifier.weight(1f))
                StackedActionButton("Share", MaterialSymbols.Rounded.Share, {}, Modifier.weight(1f), enabled = false)
                StackedActionButton("Save", MaterialSymbols.Rounded.Save, {}, Modifier.weight(1f))
            }
        }
        Specimen("StackedActionButton, dense") {
            Row {
                StackedActionButton("Translate", MaterialSymbols.Rounded.Translate, {
                }, Modifier.weight(1f), dense = true)
                StackedActionButton("Upscale", MaterialSymbols.Rounded.AutoAwesome, {
                }, Modifier.weight(1f), dense = true)
                StackedActionButton("Crop", MaterialSymbols.Rounded.Crop, {}, Modifier.weight(1f), dense = true)
            }
        }
        Specimen("ContentButton") {
            ContentButton({}) { Text("Any content", role = TextRole.Body) }
        }
        Specimen("PageActions", bleeds = true) {
            PageActions(
                PageAction("Create an account", {}, MaterialSymbols.Rounded.AccountCircle),
                others = listOf(
                    PageAction("Link this device", {
                    }, MaterialSymbols.Rounded.QrCode2),
                    PageAction("Not now", {}),
                ),
            )
        }
        Specimen("RefreshButton") {
            SideBySide {
                RefreshButton({})
                RefreshButton({}, enabled = false)
            }
        }
    },
    specimens(
        "floating-buttons",
        "Floating and download buttons",
        "FloatingActionButton",
        "SmallFloatingActionButton",
        "FloatingControl",
        "ResumeButton",
        "DownloadIndicator",
        "FloatingChip",
        "FloatingNote",
    ) {
        Specimen("FloatingActionButton: with its label, folded, loading; a small one; a control") {
            SideBySide {
                FloatingActionButton("Resume", MaterialSymbols.RoundedFilled.PlayArrow, {})
                FloatingActionButton("Resume", MaterialSymbols.RoundedFilled.PlayArrow, {}, expanded = false)
                FloatingActionButton("Resume", MaterialSymbols.RoundedFilled.PlayArrow, {}, loading = true)
                SmallFloatingActionButton(MaterialSymbols.Rounded.ArrowDownward, "Jump", {})
                FloatingControl { SampleDownload(DownloadIndicatorState.DOWNLOADING) }
            }
        }
        Specimen("FloatingActionButton filled: barely begun, part way, nearly done, done, loading, folded") {
            SideBySide {
                listOf(0.02f, 0.4f, 0.96f, 1f).forEach {
                    FloatingActionButton("Resume · Ch. 6", MaterialSymbols.RoundedFilled.PlayArrow, {}, progress = it)
                }
                FloatingActionButton(
                    "Resume · Ch. 1123.5",
                    MaterialSymbols.RoundedFilled.PlayArrow,
                    {},
                    loading = true,
                    progress = 0.55f,
                )
                FloatingActionButton(
                    "Resume",
                    MaterialSymbols.RoundedFilled.PlayArrow,
                    {},
                    expanded = false,
                    progress = 0.55f,
                )
            }
        }
        Specimen("ResumeButton: no progress, a third, nearly done") {
            SideBySide {
                ResumeButtonSize.entries.forEach { size ->
                    listOf(null, 0.33f, 0.95f).forEach { ResumeButton(size, {}, "Resume", progress = it) }
                }
            }
        }
        Specimen("DownloadIndicator: each state, off, then a group's shares") {
            SideBySide {
                DownloadIndicatorState.entries.forEach { SampleDownload(it) }
                SampleDownload(DownloadIndicatorState.NOT_DOWNLOADED, enabled = false)
                SampleDownload(DownloadIndicatorState.NOT_DOWNLOADED, share = DownloadedShare(3, 8))
                SampleDownload(DownloadIndicatorState.DOWNLOADING, share = DownloadedShare(5, 8, failed = 1))
                SampleDownload(DownloadIndicatorState.DOWNLOADING, share = DownloadedShare(70, 220))
                SampleDownload(DownloadIndicatorState.DOWNLOADED, share = DownloadedShare(2, 2))
                SampleDownload(DownloadIndicatorState.DOWNLOADED, share = DownloadedShare(5, 5))
                SampleDownload(DownloadIndicatorState.DOWNLOADED, share = DownloadedShare(8, 8))
                SampleDownload(DownloadIndicatorState.DOWNLOADED, enabled = false)
            }
        }
        Specimen("FloatingChip and FloatingNote") {
            SideBySide {
                FloatingChip("12 new", MaterialSymbols.Rounded.ArrowUpward, {})
                FloatingChip("12 new", MaterialSymbols.Rounded.ArrowUpward, {}, loading = true)
                FloatingNote("From your tablet, 5 minutes ago", icon = MaterialSymbols.Rounded.Devices)
                FloatingNote(
                    "The Lighthouse Keeper's Daughter and the Town That Forgot the Sea, Part Two: The Long Winter " +
                        "Before the Ships Came Back, With the Letters She Never Sent and the Map Nobody Could Read",
                )
            }
        }
    },
    specimens(
        "chips",
        "Chips",
        "ChipRow", "AssistChip", "FilterChip", "InputChip", "SuggestionChip", "TriStateChip", "ChipsRow",
    ) {
        Specimen("FilterChip: off, on, icon, count, tag, disabled") {
            SideBySide {
                FilterChip("Manga", false, {})
                FilterChip("Manga", true, {})
                FilterChip("Anime", false, {}, icon = MaterialSymbols.Rounded.LiveTv)
                FilterChip("Anime", true, {}, icon = MaterialSymbols.Rounded.LiveTv)
                FilterChip("Books", false, {}, count = 128)
                FilterChip("Books", true, {}, count = 128)
                FilterChip("Books", true, {}, tag = "18+")
                FilterChip("Off", false, {}, enabled = false)
                FilterChip("Off, on", true, {}, enabled = false)
            }
        }
        Specimen("TriStateChip: ignored, included, excluded") {
            SideBySide { TriState.entries.forEach { TriStateChip("Romance", it, {}) } }
        }
        Specimen("AssistChip, SuggestionChip") {
            SideBySide {
                AssistChip("English", {}, trailingIcon = MaterialSymbols.Rounded.ArrowDropDown)
                AssistChip("Add a tag", {}, icon = MaterialSymbols.Rounded.Add)
                AssistChip("Off", {}, enabled = false)
                SuggestionChip("Slice of life", {})
                SuggestionChip("Recent", {}, icon = MaterialSymbols.Rounded.History)
                SuggestionChip("Off", {}, enabled = false)
            }
        }
        Specimen("InputChip: plain, selected, removable, excluded, disabled") {
            SideBySide {
                InputChip("isekai", {})
                InputChip("isekai", {}, selected = true)
                InputChip("isekai", {}, onRemove = {})
                InputChip("isekai", {}, onRemove = {}, excluded = true)
                InputChip("isekai", {}, onRemove = {}, enabled = false)
            }
        }
        Specimen("ChipRow, scrolling and wrapping") {
            listOf(false, true).forEach { wrap ->
                ChipRow(wrap) {
                    listOf("Action", "Adventure", "Comedy", "Drama", "Slice of life", "Supernatural").forEach {
                        SuggestionChip(it, {})
                    }
                }
            }
        }
        Specimen("ChipsRow under a group header", bleeds = true) {
            RowGroup {
                row {
                    ChipsRow("Quick filters", supportingText = "Keeps to what this source offers") {
                        FilterChip("Unread", true, {})
                        FilterChip("Downloaded", false, {})
                        FilterChip("Completed", false, {})
                    }
                }
            }
        }
    },
)

@Composable
private fun SampleDownload(state: DownloadIndicatorState, enabled: Boolean = true, share: DownloadedShare? = null) {
    DownloadIndicator(
        enabled = enabled,
        downloadStateProvider = { state },
        downloadProgressProvider = { SAMPLE_PERCENT },
        startContentDescription = "Download",
        errorContentDescription = "Failed",
        queuedContentDescription = "Queued",
        downloadingContentDescription = "Downloading",
        downloadedContentDescription = "Downloaded",
        partlyDownloadedContentDescription = { "${it.downloaded} of ${it.total} downloaded" },
        startNowText = "Start now",
        cancelText = "Cancel",
        deleteText = "Delete",
        deleteDownloadedText = "Delete downloaded",
        failureTexts = DownloadFailureTexts(
            retry = "Retry",
            cancel = "Cancel download",
            downloadRest = "Download the rest",
            downloadAgain = "Download again",
            failedShare = { "${it.failed} of ${it.total} failed" },
        ),
        failureReasonProvider = { "No Internet connection" },
        onClick = {},
        downloadedShareProvider = { share },
    )
}

private const val SAMPLE_PERCENT = 40

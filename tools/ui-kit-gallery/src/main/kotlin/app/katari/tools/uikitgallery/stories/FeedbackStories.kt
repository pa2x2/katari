package app.katari.tools.uikitgallery.stories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.CloudOff
import app.katari.icons.materialsymbols.rounded.Devices
import app.katari.icons.materialsymbols.rounded.Public
import app.katari.icons.materialsymbols.rounded.Refresh
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.feedback.AppMessages
import app.katari.presentation.kit.feedback.AppMessagesHost
import app.katari.presentation.kit.feedback.MessageAction
import app.katari.presentation.kit.feedback.MessageRow
import app.katari.presentation.kit.feedback.NoResults
import app.katari.presentation.kit.feedback.OfferNote
import app.katari.presentation.kit.feedback.PointerTooltip
import app.katari.presentation.kit.feedback.ProblemAction
import app.katari.presentation.kit.feedback.ProblemCard
import app.katari.presentation.kit.feedback.ScreenMessagesHost
import app.katari.presentation.kit.feedback.ScreenMessagesOverlay
import app.katari.presentation.kit.feedback.SnackbarHostState
import app.katari.presentation.kit.feedback.StatusLine
import app.katari.presentation.kit.feedback.StatusStrip
import app.katari.presentation.kit.feedback.StatusStripTone
import app.katari.presentation.kit.feedback.rememberScreenMessages
import app.katari.presentation.kit.mascot.PonFace
import app.katari.presentation.kit.navigation.AppBar
import app.katari.presentation.kit.navigation.Scaffold
import app.katari.presentation.kit.progress.CircularProgressIndicator
import app.katari.presentation.kit.progress.CombinedCircularProgressIndicator
import app.katari.presentation.kit.progress.LinearProgressIndicator
import app.katari.presentation.kit.progress.LoadingIndicator
import app.katari.presentation.kit.progress.ProgressSize
import app.katari.presentation.kit.progress.SegmentedRing
import app.katari.presentation.kit.progress.WavyProgressIndicator
import app.katari.presentation.kit.surface.GroupCard
import app.katari.presentation.kit.surface.OverlayPanel
import app.katari.presentation.kit.theme.EInkScreen
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.tools.uikitgallery.story.SideBySide
import app.katari.tools.uikitgallery.story.Specimen
import app.katari.tools.uikitgallery.story.specimens
import app.katari.tools.uikitgallery.story.window

internal val FeedbackStories = listOf(
    specimens(
        "progress",
        "Progress",
        "LoadingIndicator",
        "CircularProgressIndicator",
        "LinearProgressIndicator",
        "CombinedCircularProgressIndicator",
        "WavyProgressIndicator",
        "SegmentedRing",
    ) {
        Specimen("LoadingIndicator, still on e-ink; CircularProgressIndicator by size, Combined") {
            SideBySide {
                LoadingIndicator()
                EInkScreen(true) { LoadingIndicator() }
                ProgressSize.entries.forEach { size ->
                    CircularProgressIndicator(size = size)
                    CircularProgressIndicator(size = size, progress = { 0.4f })
                }
                CombinedCircularProgressIndicator({ 0.4f })
            }
        }
        Specimen("LinearProgressIndicator: none, part, all, on a container") {
            Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m)) {
                listOf(0f, 0.4f, 1f).forEach { LinearProgressIndicator(Modifier.fillMaxWidth(), { it }) }
                GroupCard { LinearProgressIndicator(Modifier.fillMaxWidth().padding(KatariTheme.spacing.m), { 0.4f }) }
            }
        }
        Specimen("WavyProgressIndicator: running from start to end, paused, without an amount") {
            Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m)) {
                listOf(0f, 0.05f, 0.4f, 0.96f, 1f).forEach { WavyProgressIndicator(progress = { it }) }
                WavyProgressIndicator(progress = { 0.4f }, running = false)
                WavyProgressIndicator()
            }
        }
        Specimen("SegmentedRing: 0, 3 and 8 of 8, with failures, many") {
            SideBySide {
                SegmentedRing(8, 0f)
                SegmentedRing(8, 3f)
                SegmentedRing(8, 8f)
                SegmentedRing(8, 3f, failed = 2)
                SegmentedRing(220, 70f)
            }
        }
    },
    specimens(
        "messages",
        "Messages",
        "StatusStrip",
        "StatusLine",
        "MessageRow",
        "OfferNote",
        "ProblemCard",
        "NoResults",
    ) {
        Specimen("StatusStrip tones", bleeds = true) {
            StatusStripTone.entries.forEach { StatusStrip("Incognito mode", it) }
            StatusStrip("Updating library, 12 of 80", StatusStripTone.Primary, waiting = true, progress = {
                0.15f
            }, actionLabel = "Cancel")
        }
        Specimen("StatusLine", bleeds = true) {
            StatusLine({}) { Text("Updated 5 minutes ago") }
            StatusLine({}, progress = { 0.3f }, actionLabel = "Cancel", mascot = PonFace.LookingHard) {
                Text("Checking for updates", role = TextRole.Body)
                Text("24 of 80 titles")
            }
        }
        Specimen("MessageRow, short and long") {
            OverlayPanel {
                MessageRow({
                    Text("Couldn't load more", role = TextRole.Body)
                }) { Button("Retry", {}, style = ButtonStyle.Text) }
            }
            OverlayPanel {
                MessageRow({
                    Text(
                        "The translation engine needs a model of 45 MB before it can read this page",
                        role = TextRole.Body,
                    )
                }) {
                    Button("Not now", {}, style = ButtonStyle.Text)
                    Button("Download", {}, style = ButtonStyle.Text)
                }
            }
        }
        Specimen("OfferNote") {
            OfferNote("Tablet is at page 48", "You are on page 12 here.", "Go there", {
            }, {}, icon = MaterialSymbols.Rounded.Devices)
        }
        Specimen("ProblemCard") {
            ProblemCard(
                MaterialSymbols.Rounded.CloudOff,
                "Couldn't reach the source",
                "The server took too long to answer.",
                listOf(
                    ProblemAction("Retry", {
                    }, MaterialSymbols.Rounded.Refresh),
                    ProblemAction("Web view", {}, MaterialSymbols.Rounded.Public),
                ),
            )
        }
        Specimen("NoResults") { NoResults() }
    },
    window(
        "tooltip-snackbar",
        "Snackbars",
        "SnackbarHost",
        "Tooltip",
        "HoverTooltip",
        "PointerTooltip",
        "rememberScreenMessages",
    ) {
        val host = remember { SnackbarHostState() }
        LaunchedEffect(host) { host.showSnackbar("Moved 3 titles to Reading", "Undo", withDismissAction = true) }
        Scaffold(topBar = { AppBar("Library") }, snackbarHostState = host) { padding ->
            Box(Modifier.fillMaxSize()) { PointerTooltip("A tooltip that follows the pointer", Offset(120f, 400f)) }
        }
    },
    window("screen-messages", "A message of the screen it is on", "ScreenMessagesHost") {
        ScreenMessagesHost {
            Scaffold(topBar = { AppBar("Library") }) { padding ->
                Text("The message stays with this screen", Modifier.padding(padding).padding(KatariTheme.spacing.l))
            }
            ShowMessage()
        }
    },
    window("screen-messages-overlay", "A message over a viewer", "ScreenMessagesOverlay") {
        ScreenMessagesHost {
            SampleArt(3)
            ScreenMessagesOverlay()
            ShowMessage()
        }
    },
    window("app-messages", "A message of the app, on the screen in front", "AppMessagesHost") {
        val messages = remember { AppMessages() }
        AppMessagesHost(messages) {
            ScreenMessagesHost { BehindOverlay() }
        }
        LaunchedEffect(messages) { messages.show("Backup finished", action = MessageAction("Open", {})) }
    },
)

@Composable
private fun ShowMessage() {
    val messages = rememberScreenMessages()
    LaunchedEffect(messages) {
        // Until the screen shows, its message would go to the app
        repeat(2) { withFrameNanos {} }
        messages.show("Moved 3 titles to Reading", action = MessageAction("Undo", {}))
    }
}

package app.katari.appupdate.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import app.katari.appupdate.check.Change
import app.katari.appupdate.check.ChangeKind
import app.katari.appupdate.check.UpdateNotes
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.KeyboardArrowDown
import app.katari.icons.materialsymbols.rounded.KeyboardArrowUp
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonSize
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.presentation.components.MarkdownRender
import eu.kanade.presentation.components.rememberMarkdownLine
import kotlinx.coroutines.launch
import org.intellij.markdown.flavours.gfm.GFMFlavourDescriptor
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/** What every release since the installed version changed: the highlights, then one section per kind of change. */
@Composable
internal fun ReleaseNotes(notes: UpdateNotes) {
    if (notes.prefaces.isNotEmpty()) {
        val flavour = remember { GFMFlavourDescriptor() }
        UpdateNotesSection(title = null) {
            notes.prefaces.forEach { MarkdownRender(content = it, flavour = flavour) }
        }
    }
    notes.highlights?.let { ChangesSection(it, highlighted = true) }
    notes.kinds.forEach { ChangesSection(it) }
}

/** A long list shows its first [CHANGES_SHOWN] changes until opened, and the rest unfold under them. */
@Composable
private fun ChangesSection(kind: ChangeKind, highlighted: Boolean = false) {
    val changes = kind.changes
    var open by rememberSaveable(kind.heading) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val section = remember { BringIntoViewRequester() }
    val motion = KatariTheme.motion
    val hidden = changes.size - CHANGES_SHOWN
    UpdateNotesSection(
        title = kind.heading,
        modifier = Modifier.bringIntoViewRequester(section),
        count = changes.size.takeUnless { highlighted },
        highlighted = highlighted,
        footer = if (hidden > 0) {
            {
                ShowMoreButton(
                    hidden = hidden,
                    open = open,
                    onClick = {
                        open = !open
                        // The button is at the end of the list, so closing a long one would leave the page far past it
                        if (!open) scope.launch { section.bringIntoView(Rect(Offset.Zero, radius = 0f)) }
                    },
                )
            }
        } else {
            null
        },
    ) {
        ChangeLines(changes, 0..<minOf(CHANGES_SHOWN, changes.size))
        if (hidden > 0) {
            AnimatedVisibility(
                visible = open,
                enter = expandVertically(motion.move(), expandFrom = Alignment.Top) + fadeIn(motion.fade()),
                exit = shrinkVertically(motion.move(), shrinkTowards = Alignment.Top) + fadeOut(motion.fade()),
            ) {
                ChangeLines(changes, CHANGES_SHOWN..<changes.size)
            }
        }
    }
}

@Composable
private fun ShowMoreButton(hidden: Int, open: Boolean, onClick: () -> Unit) {
    Button(
        label = if (open) {
            stringResource(MR.strings.action_show_fewer)
        } else {
            pluralStringResource(MR.plurals.action_show_more, hidden, hidden)
        },
        onClick = onClick,
        style = ButtonStyle.Text,
        size = ButtonSize.Small,
        icon = if (open) MaterialSymbols.Rounded.KeyboardArrowUp else MaterialSymbols.Rounded.KeyboardArrowDown,
    )
}

/** The changes at [shown], each area named once above its own. */
@Composable
private fun ChangeLines(changes: List<Change>, shown: IntRange) {
    val spacing = KatariTheme.spacing
    Column {
        shown.forEach { index ->
            val change = changes[index]
            val startsArea = index == 0 || change.area != changes[index - 1].area
            Column(
                Modifier.padding(
                    top = when {
                        index == 0 -> KatariTheme.sizes.none
                        startsArea -> spacing.l
                        else -> spacing.s
                    },
                ),
            ) {
                if (startsArea) change.area?.let { Text(text = it, role = TextRole.SectionTitle) }
                Text(text = rememberMarkdownLine(change.text), role = TextRole.Body)
            }
        }
    }
}

private const val CHANGES_SHOWN = 3

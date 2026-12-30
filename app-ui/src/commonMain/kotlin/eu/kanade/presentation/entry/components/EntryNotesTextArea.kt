package eu.kanade.presentation.entry.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.style.TextDecoration
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.FormatListBulleted
import app.katari.icons.materialsymbols.rounded.FormatBold
import app.katari.icons.materialsymbols.rounded.FormatItalic
import app.katari.icons.materialsymbols.rounded.FormatListNumbered
import app.katari.icons.materialsymbols.rounded.FormatUnderlined
import app.katari.presentation.kit.button.ButtonGroupDivider
import app.katari.presentation.kit.button.IconToggleButton
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.content.documentSpanStyle
import app.katari.presentation.kit.field.RichTextField
import app.katari.presentation.kit.theme.KatariTheme
import com.mohamedrejeb.richeditor.model.rememberRichTextState
import eu.kanade.presentation.entry.EntryNotesScreen
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.time.Duration.Companion.seconds

@OptIn(FlowPreview::class)
@Composable
fun EntryNotesTextArea(
    state: EntryNotesScreen.State,
    onUpdate: (String) -> Unit,
    onFinish: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val richTextState = rememberRichTextState()

    DisposableEffect(scope, richTextState) {
        snapshotFlow { richTextState.annotatedString }
            .debounce(0.25.seconds)
            .distinctUntilChanged()
            .map { richTextState.toMarkdown() }
            .onEach { onUpdate(it) }
            .launchIn(scope)

        onDispose {
            onFinish(richTextState.toMarkdown())
        }
    }
    LaunchedEffect(Unit) {
        richTextState.setMarkdown(state.notes)
        richTextState.config.unorderedListIndent = 4
        richTextState.config.orderedListIndent = 20
    }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(focusRequester) {
        focusRequester.requestFocus()
    }
    val textLength = remember(richTextState.annotatedString) { richTextState.toText().length }

    Column(
        modifier = modifier
            .padding(horizontal = KatariTheme.spacing.s)
            .fillMaxSize(),
    ) {
        RichTextField(
            state = richTextState,
            placeholder = stringResource(MR.strings.notes_placeholder),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .focusRequester(focusRequester),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .padding(vertical = KatariTheme.spacing.s)
                .fillMaxWidth(),
        ) {
            LazyRow(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xxs),
            ) {
                item {
                    EntryNotesTextAreaButton(
                        onClick = { richTextState.toggleSpanStyle(BoldSpan) },
                        isSelected = richTextState.currentSpanStyle.includes(BoldSpan),
                        icon = MaterialSymbols.Rounded.FormatBold,
                    )
                }
                item {
                    EntryNotesTextAreaButton(
                        onClick = { richTextState.toggleSpanStyle(ItalicSpan) },
                        isSelected = richTextState.currentSpanStyle.includes(ItalicSpan),
                        icon = MaterialSymbols.Rounded.FormatItalic,
                    )
                }
                item {
                    EntryNotesTextAreaButton(
                        onClick = { richTextState.toggleSpanStyle(UnderlineSpan) },
                        isSelected = richTextState.currentSpanStyle.textDecoration
                            ?.contains(TextDecoration.Underline)
                            ?: false,
                        icon = MaterialSymbols.Rounded.FormatUnderlined,
                    )
                }
                item {
                    ButtonGroupDivider()
                }
                item {
                    EntryNotesTextAreaButton(
                        onClick = { richTextState.toggleUnorderedList() },
                        isSelected = richTextState.isUnorderedList,
                        icon = MaterialSymbols.AutoMirroredRounded.FormatListBulleted,
                    )
                }
                item {
                    EntryNotesTextAreaButton(
                        onClick = { richTextState.toggleOrderedList() },
                        isSelected = richTextState.isOrderedList,
                        icon = MaterialSymbols.Rounded.FormatListNumbered,
                    )
                }
            }

            Box(
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = textLength.toString(),
                    modifier = Modifier.padding(KatariTheme.spacing.xs),
                )
            }
        }
    }
}

@Composable
private fun EntryNotesTextAreaButton(
    onClick: () -> Unit,
    icon: ImageVector,
    isSelected: Boolean,
) {
    IconToggleButton(
        icon = icon,
        contentDescription = icon.name,
        checked = isSelected,
        onCheckedChange = { onClick() },
        filled = true,
    )
}

/** Whether the style already applies [toggle], so adding it would change nothing. */
private fun SpanStyle.includes(toggle: SpanStyle): Boolean = merge(toggle) == this

private val BoldSpan = documentSpanStyle(weight = 700)
private val ItalicSpan = documentSpanStyle(italic = true)
private val UnderlineSpan = documentSpanStyle(textDecoration = TextDecoration.Underline)

package eu.kanade.tachiyomi.ui.browse.source.preferences

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.katari.presentation.kit.list.SliderRow
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.widget.ListPreferenceWidget
import eu.kanade.presentation.more.settings.widget.MultiSelectListPreferenceWidget
import eu.kanade.presentation.more.settings.widget.SwitchPreferenceWidget
import eu.kanade.presentation.more.settings.widget.TextPreferenceWidget

/**
 * A source's sections as settings items: a titled section becomes a group with its header and card, rows outside
 * any category share a card at the top level.
 */
internal fun sourcePreferenceItems(sections: List<SourcePreferenceSection>): List<Preference> =
    sections.flatMap { section ->
        val rows = section.nodes.map { node ->
            Preference.PreferenceItem.CustomPreference(title = node.title) { SourcePreferenceRow(node) }
        }
        val title = section.title
        if (title == null) rows else listOf(Preference.PreferenceGroup(title = title, preferenceItems = rows))
    }

/** One of a source's settings as a row, whose changes go through the source at once. */
@Composable
internal fun SourcePreferenceRow(node: SourcePreferenceNode) {
    when (node) {
        is SourcePreferenceNode.Toggle -> SwitchPreferenceWidget(
            title = node.title,
            subtitle = node.summary,
            checked = node.checked,
            enabled = node.enabled,
            onCheckedChanged = { node.toggle() },
        )
        is SourcePreferenceNode.Choice -> ListPreferenceWidget(
            value = node.value,
            title = node.title,
            subtitle = node.summary,
            icon = null,
            isProfileSpecific = false,
            entries = node.entries,
            enabled = node.enabled,
            onValueChange = { value -> value?.let(node.choose) },
        )
        is SourcePreferenceNode.MultiChoice -> MultiSelectListPreferenceWidget(
            values = node.values,
            title = node.title,
            subtitle = node.summary,
            icon = null,
            entries = node.entries,
            enabled = node.enabled,
            onValuesChange = node.choose,
        )
        is SourcePreferenceNode.Text -> SourceTextPreferenceRow(node)
        is SourcePreferenceNode.Slider -> SliderRow(
            title = node.title,
            value = node.value,
            valueRange = node.range,
            onValueChange = node.slide,
            subtitle = node.summary,
            steps = with(node.range) { ((last - first) / step - 1).coerceAtLeast(0) },
            enabled = node.enabled,
        )
        is SourcePreferenceNode.Action -> TextPreferenceWidget(
            title = node.title,
            subtitle = node.summary,
            enabled = node.enabled,
            onPreferenceClick = node.click,
        )
    }
}

@Composable
private fun SourceTextPreferenceRow(node: SourcePreferenceNode.Text) {
    // The source's bind listener runs on every opening, as it does for androidx's dialog.
    var input by remember { mutableStateOf<SourceEditTextInput?>(null) }
    TextPreferenceWidget(
        title = node.title,
        subtitle = node.summary,
        enabled = node.enabled,
        onPreferenceClick = { input = node.input() },
    )
    input?.let {
        SourceEditTextDialog(
            title = node.dialogTitle,
            message = node.dialogMessage,
            input = it,
            onDismissRequest = { input = null },
            onConfirm = { text ->
                input = null
                node.enter(text)
            },
        )
    }
}

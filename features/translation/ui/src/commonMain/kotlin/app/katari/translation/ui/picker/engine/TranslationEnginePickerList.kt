package app.katari.translation.ui.picker.engine

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.sheet.ListWithDetails
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.translation.api.engine.TranslationEngineId
import app.katari.translation.api.engine.TranslationEngineState

/** Every engine there is: a ready one can be chosen, and another set up from its card. */
@Composable
fun TranslationEnginePickerList(
    engines: List<TranslationEngineState>,
    selected: TranslationEngineId?,
    onSelect: (TranslationEngineId) -> Unit,
    onOpenSetup: (TranslationEngineId) -> Unit,
    onOpenDocumentation: (String) -> Unit,
    modifier: Modifier = Modifier,
    showMissingSelectionNotice: Boolean = false,
    footerLabel: String? = null,
    onFooterClick: (() -> Unit)? = null,
) {
    val picker = remember(engines, selected) {
        projectTranslationEnginePicker(engines, selected)
    }
    var detailsEngineId by remember { mutableStateOf<TranslationEngineId?>(null) }

    ListWithDetails(
        modifier = modifier.fillMaxWidth(),
        list = {
            RowList(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(KatariTheme.spacing.contentInset),
                verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m),
            ) {
                if (
                    showMissingSelectionNotice &&
                    selected != null &&
                    isTranslationEngineSelectionMissing(engines, selected)
                ) {
                    item(key = "missing-selection") {
                        TranslationMissingEngineCard(selected)
                    }
                }
                items(picker.cards, key = { it.state.engine.id.value }) { model ->
                    TranslationEngineCard(
                        model = model,
                        onSelect = onSelect,
                        onOpenSetup = onOpenSetup,
                        onOpenDetails = { detailsEngineId = model.state.engine.id },
                    )
                }
                if (footerLabel != null && onFooterClick != null) {
                    item(key = "footer") {
                        Button(
                            label = footerLabel,
                            onClick = onFooterClick,
                            modifier = Modifier.fillMaxWidth(),
                            style = ButtonStyle.Text,
                        )
                    }
                }
            }
        },
        details = { detailsBeside ->
            val shown = detailsEngineId ?: selected.takeIf { detailsBeside }
            val model = picker.cards.firstOrNull { it.state.engine.id == shown }
                ?: picker.cards.firstOrNull()?.takeIf { detailsBeside }
            model?.let {
                TranslationEngineDetailsSheet(
                    model = it,
                    onDismissRequest = { detailsEngineId = null },
                    onOpenUrl = onOpenDocumentation,
                )
            }
        },
    )
}

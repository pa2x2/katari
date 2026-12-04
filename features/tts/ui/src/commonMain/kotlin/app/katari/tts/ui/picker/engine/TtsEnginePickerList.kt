package app.katari.tts.ui.picker.engine

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.layout.ListWithDetails
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.tts.api.engine.TtsEngineId
import app.katari.tts.api.engine.TtsEngineInspection

@Composable
fun TtsEnginePickerList(
    inspection: TtsEngineInspection,
    setupEngines: Set<TtsEngineId>,
    onSelect: (TtsEngineId) -> Unit,
    onOpenSetup: (TtsEngineId) -> Unit,
    onOpenDocumentation: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedEngine = inspection.selectedEngine
    val cards = remember(inspection.engines, selectedEngine, setupEngines) {
        inspection.engines.map { state ->
            projectTtsEngineCard(state, selectedEngine, state.engine.id in setupEngines)
        }
    }
    var detailsEngineId by remember { mutableStateOf<TtsEngineId?>(null) }

    ListWithDetails(
        modifier = modifier.fillMaxSize(),
        list = {
            RowList(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(KatariTheme.spacing.contentInset),
                verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m),
            ) {
                if (
                    selectedEngine != null &&
                    inspection.engines.none { it.engine.id == selectedEngine }
                ) {
                    item(key = "missing-selection") {
                        TtsMissingEngineCard(selectedEngine)
                    }
                }
                items(cards, key = { it.state.engine.id.value }) { model ->
                    TtsEngineCard(
                        model = model,
                        onSelect = onSelect,
                        onOpenSetup = onOpenSetup,
                        onOpenDetails = { detailsEngineId = model.state.engine.id },
                    )
                }
            }
        },
        details = { detailsBeside ->
            val shown = detailsEngineId ?: selectedEngine.takeIf { detailsBeside }
            val model =
                cards.firstOrNull { it.state.engine.id == shown } ?: cards.firstOrNull()?.takeIf { detailsBeside }
            model?.let {
                TtsEngineDetailsSheet(
                    model = it,
                    onDismissRequest = { detailsEngineId = null },
                    onOpenUrl = onOpenDocumentation,
                )
            }
        },
    )
}

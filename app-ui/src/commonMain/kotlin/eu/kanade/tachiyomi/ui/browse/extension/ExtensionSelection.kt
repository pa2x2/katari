package eu.kanade.tachiyomi.ui.browse.extension

import androidx.compose.runtime.Immutable
import eu.kanade.tachiyomi.extension.model.Extension

/** The installed extensions picked on the list, with what can be done to them together. */
@Immutable
class ExtensionSelection(private val items: List<ExtensionUiModel.Item>) {
    val count: Int = items.size

    val keys: Set<String> = items.mapTo(LinkedHashSet()) { it.key }

    val extensions: List<Extension.Installed> = items.mapNotNull { it.extension as? Extension.Installed }

    val loaded: List<Extension.Loaded> = extensions.filterIsInstance<Extension.Loaded>()

    val updates: List<Extension.Installed> = items
        .filter { it.installStep.isCompleted() }
        .mapNotNull { it.extension as? Extension.Installed }
        .filter { it.hasUpdate }

    private val loadedItems = items.filter { it.extension is Extension.Loaded }

    val canTurnOff: Boolean = loadedItems.any { !it.sourcesTurnedOff }

    val canTurnOn: Boolean = !canTurnOff && loadedItems.any { it.canTurnOn }

    val allIncognito: Boolean = loadedItems.all { it.isIncognito }
}

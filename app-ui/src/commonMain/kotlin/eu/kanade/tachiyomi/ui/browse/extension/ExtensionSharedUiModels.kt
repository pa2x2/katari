package eu.kanade.tachiyomi.ui.browse.extension

import androidx.compose.runtime.Immutable
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.extension.model.Extension
import eu.kanade.tachiyomi.extension.model.InstallStep
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.ui.browse.ContentTypeFilter

typealias ItemGroups = Map<ExtensionUiModel.Header, List<ExtensionUiModel.Item>>

object ExtensionUiModel {
    sealed interface Header {
        val key: String

        data class Resource(val textRes: StringResource) : Header {
            override val key: String get() = "extensionHeader-$textRes"
        }

        data class Text(val lang: String, val text: String) : Header {
            override val key: String get() = "extensionHeader-$lang"
        }
    }

    data class Item(
        val extension: Extension,
        val installStep: InstallStep,
        /** Whether every source of the installed extension is turned off in the open profile. */
        val sourcesTurnedOff: Boolean = false,
    ) {
        val key: String
            get() = when (extension) {
                is Extension.NotLoaded -> "extension-not-loaded-${extension.pkgName}"
                is Extension.Loaded -> "extension-loaded-${extension.pkgName}"
                is Extension.Available ->
                    "extension-available-${extension.store.indexUrl}-${extension.pkgName}-" +
                        extension.sources.joinToString("-") { it.id.toString() }
            }
    }
}

/** Installing [listing] would replace [installed], which came from another store. */
@Immutable
data class ExtensionReplacement(
    val listing: Extension.Available,
    val installed: Extension.Installed,
)

@Immutable
data class ExtensionListState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val items: ItemGroups = mutableMapOf(),
    val updates: Int = 0,
    val searchQuery: String? = null,
    val filter: ExtensionFilterState = ExtensionFilterState(),
) {
    val isEmpty = items.isEmpty()
}

@Immutable
data class ExtensionFilterState(
    val languages: List<String> = emptyList(),
    val enabledLanguages: Set<String> = emptySet(),
    val contentTypes: ContentTypeFilter = ContentTypeFilter(),
    val stores: ExtensionStoreFilter = ExtensionStoreFilter(),
) {
    val enabledLanguageCount: Int
        get() = languages.count(enabledLanguages::contains)

    // The languages are the ones the person reads, shared with Sources and global search, not a narrowing of this list
    val activeFilterCount: Int
        get() = (if (contentTypes.isActive) 1 else 0) + (if (stores.isActive) 1 else 0)

    val selectedEntryTypes: Set<EntryType>
        get() = contentTypes.entryTypes
}

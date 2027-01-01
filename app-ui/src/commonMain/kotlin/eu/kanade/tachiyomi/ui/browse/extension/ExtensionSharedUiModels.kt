package eu.kanade.tachiyomi.ui.browse.extension

import androidx.compose.runtime.Immutable
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.extension.model.InstalledExtensionSort
import eu.kanade.domain.extension.usage.ExtensionUsage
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
        /** What the profiles have from it; null for one that isn't loaded, whose sources aren't known. */
        val usage: ExtensionUsage? = null,
        /** Whether every source of the installed extension is turned off in the open profile. */
        val sourcesTurnedOff: Boolean = false,
        /** Whether turning its sources on lists any: not while the languages of all of them are off too. */
        val canTurnOn: Boolean = false,
        /** Whether the open profile keeps nothing read from it in History. */
        val isIncognito: Boolean = false,
        /** False for an update that is listed although a filter leaves it out. */
        val matchesFilters: Boolean = true,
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
    val sort: InstalledExtensionSort = InstalledExtensionSort.NAME,
    val openProfileId: Long? = null,
    val profileNames: Map<Long, String> = emptyMap(),
) {
    val isEmpty = items.isEmpty()

    /** The rows that can be selected, in their order. */
    val installed: List<ExtensionUiModel.Item> by lazy {
        items.values.flatten().filter { it.extension is Extension.Installed }
    }
}

@Immutable
data class ExtensionFilterState(
    val languages: List<String> = emptyList(),
    val enabledLanguages: Set<String> = emptySet(),
    val contentTypes: ContentTypeFilter = ContentTypeFilter(),
    val stores: ExtensionStoreFilter = ExtensionStoreFilter(),
    /** Only the installed extensions no profile uses. */
    val unusedOnly: Boolean = false,
) {
    val enabledLanguageCount: Int
        get() = languages.count(enabledLanguages::contains)

    // The languages are the ones the person reads, shared with Sources and global search, not a narrowing of this list
    val activeFilterCount: Int
        get() = listOf(contentTypes.isActive, stores.isActive, unusedOnly).count { it }

    val selectedEntryTypes: Set<EntryType>
        get() = contentTypes.entryTypes
}

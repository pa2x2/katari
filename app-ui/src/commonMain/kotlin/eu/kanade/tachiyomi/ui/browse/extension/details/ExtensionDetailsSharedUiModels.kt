package eu.kanade.tachiyomi.ui.browse.extension.details

import androidx.compose.runtime.Immutable
import eu.kanade.domain.extension.usage.ExtensionUsage
import eu.kanade.domain.source.model.SourceFeedPreset
import eu.kanade.tachiyomi.extension.model.Extension
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.collections.immutable.ImmutableList

@Immutable
data class ExtensionDetailsSourceUiModel(
    val id: Long,
    val name: String,
    val lang: String,
    val labelAsName: Boolean,
    /** Whether another source of the extension has the same name. */
    val sharesName: Boolean,
    val enabled: Boolean,
    /** How many library titles it hides by being off. */
    val hiddenTitles: Int,
    /** Whether it has a catalogue to open. */
    val hasCatalogue: Boolean,
    val hasSettings: Boolean,
    val supportedEntryTypes: Set<EntryType>?,
)

@Immutable
data class ExtensionUsageUiModel(
    val usage: ExtensionUsage,
    val openProfileId: Long?,
    val profileNames: Map<Long, String>,
    /** Finds the open profile's titles from the extension in the library; null while it has none. */
    val librarySearch: String?,
    /** The open profile's feeds from the extension. */
    val feeds: List<Feed>,
) {
    data class Feed(
        /** The name the person gave it, shown instead of the preset's. */
        val title: String?,
        val preset: SourceFeedPreset,
    )
}

sealed interface ExtensionDetailsState {

    @Immutable
    data object Loading : ExtensionDetailsState

    @Immutable
    data object Uninstalled : ExtensionDetailsState

    @Immutable
    data class Success(
        val extension: Extension.Loaded,
        val isIncognito: Boolean,
        val sources: ImmutableList<ExtensionDetailsSourceUiModel>,
        val usage: ExtensionUsageUiModel,
        /** A file extension's site, which Extension info offers where an apk has App info; `null` for an apk. */
        val website: String? = null,
        /** The profile whose settings Clear data deletes. */
        val profileName: String = "",
    ) : ExtensionDetailsState
}

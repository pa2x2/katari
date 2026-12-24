package eu.kanade.tachiyomi.ui.browse.extension.details

import androidx.compose.runtime.Immutable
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
        /** A file extension's site, which Extension info offers where an apk has App info; `null` for an apk. */
        val website: String? = null,
        /** The profile whose settings Clear data deletes. */
        val profileName: String = "",
    ) : ExtensionDetailsState
}

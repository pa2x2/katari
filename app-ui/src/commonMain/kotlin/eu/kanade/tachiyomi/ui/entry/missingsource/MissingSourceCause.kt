package eu.kanade.tachiyomi.ui.entry.missingsource

import eu.kanade.tachiyomi.extension.model.Extension

/** Why a source is missing. */
sealed interface MissingSourceCause {
    /** Whether installing a store's listing of its extension brings the source back. */
    val isFixedByInstalling: Boolean

    data object NotInstalled : MissingSourceCause {
        override val isFixedByInstalling = true
    }

    /** Its [extension] is on the device, but doesn't run. */
    data class NotLoaded(val extension: Extension.NotLoaded) : MissingSourceCause {
        override val isFixedByInstalling: Boolean
            get() = extension.hasUpdate || extension.reason == Extension.NotLoaded.Reason.Damaged

        val isUntrusted: Boolean
            get() = extension.reason is Extension.NotLoaded.Reason.Untrusted
    }
}

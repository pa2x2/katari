package eu.kanade.tachiyomi.ui.reader.startup

import androidx.compose.runtime.Immutable
import app.katari.entry.interactions.source.EntrySignInPage
import app.katari.entry.interactions.viewer.missingsource.ViewedMissingSource
import eu.kanade.tachiyomi.ui.reader.loader.ReaderLoadException

@Immutable
internal sealed interface ReaderStartupState {
    /** [step] is null until opening reports what it is doing. */
    data class Loading(val step: ReaderStartupStep? = null) : ReaderStartupState
    data object Ready : ReaderStartupState

    data class Failed(
        val message: String,
        val canRetry: Boolean,
        /** The sign-in page of a source that answers only once the person signs in. */
        val signIn: EntrySignInPage? = null,
        val missingSource: ViewedMissingSource? = null,
    ) : ReaderStartupState
}

internal fun Throwable.toReaderStartupFailure(signIn: EntrySignInPage?): ReaderStartupState.Failed {
    return ReaderStartupState.Failed(
        message = message?.takeIf(String::isNotBlank) ?: "The selected chapter could not be opened.",
        canRetry = (this as? ReaderLoadException)?.canRetry ?: true,
        signIn = signIn,
        missingSource = (this as? ReaderLoadException)?.missingSource,
    )
}

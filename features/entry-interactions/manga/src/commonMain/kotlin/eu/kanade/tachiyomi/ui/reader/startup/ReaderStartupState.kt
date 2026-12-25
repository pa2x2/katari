package eu.kanade.tachiyomi.ui.reader.startup

import androidx.compose.runtime.Immutable
import app.katari.entry.interactions.viewer.missingsource.ViewedMissingSource
import eu.kanade.tachiyomi.ui.reader.loader.ReaderLoadException
import tachiyomi.domain.source.service.SourceFix

@Immutable
internal sealed interface ReaderStartupState {
    /** [step] is null until opening reports what it is doing. */
    data class Loading(val step: ReaderStartupStep? = null) : ReaderStartupState
    data object Ready : ReaderStartupState

    data class Failed(
        val message: String,
        val canRetry: Boolean,
        /** What the chapter's source needs of the person before it answers. */
        val fix: SourceFix? = null,
        val missingSource: ViewedMissingSource? = null,
    ) : ReaderStartupState
}

internal fun Throwable.toReaderStartupFailure(): ReaderStartupState.Failed {
    return ReaderStartupState.Failed(
        message = message?.takeIf(String::isNotBlank) ?: "The selected chapter could not be opened.",
        canRetry = (this as? ReaderLoadException)?.canRetry ?: true,
        fix = (this as? ReaderLoadException)?.fix,
        missingSource = (this as? ReaderLoadException)?.missingSource,
    )
}

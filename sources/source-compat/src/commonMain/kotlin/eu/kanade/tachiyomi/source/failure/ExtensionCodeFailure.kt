package eu.kanade.tachiyomi.source.failure

import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.source.service.ExtensionCodeException

/**
 * Whether [error] is the extension's code failing in a way that leaves the app sound: a [LinkageError], for a class of
 * the extension's that can't be loaded, verified or initialised or a member it names that the app doesn't have, or a
 * [NotImplementedError], Kotlin's `TODO()` left in the extension. Other errors still end the app: running out of
 * memory or stack needn't be the extension's doing, and leaves the app nothing safe to go on with.
 */
fun isExtensionCodeError(error: Throwable): Boolean = error is LinkageError || error is NotImplementedError

/** Runs [block], which calls into an extension, with the errors [isExtensionCodeError] names turned into exceptions. */
inline fun <T> runExtensionCode(block: () -> T): T = try {
    block()
} catch (error: Error) {
    throw if (isExtensionCodeError(error)) extensionCodeFailure(error) else error
}

@PublishedApi
internal fun extensionCodeFailure(error: Error): ExtensionCodeException =
    ExtensionCodeException(error).also { it.logcat(LogPriority.ERROR, error) { "An extension's code failed" } }

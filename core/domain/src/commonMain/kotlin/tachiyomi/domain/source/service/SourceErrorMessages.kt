package tachiyomi.domain.source.service

import app.katari.core.platform.PlatformContext

/**
 * Words an error that reaching a source raised, such as a failed refresh's, for the user: what an HTTP status, a lost
 * connection or a failing source script means rather than the exception's own text. A source that needs the person
 * signed in is named, where the caller says which source failed (sourceId). Also tells what the person can do about it.
 */
interface SourceErrorMessages {
    /** Katari's words for [error]; null when all there is to show is what whoever raised it wrote. */
    fun explanation(context: PlatformContext, error: Throwable, sourceId: Long? = null): String?

    /** [explanation], otherwise the error's own message. */
    fun message(context: PlatformContext, error: Throwable, sourceId: Long? = null): String

    /** What [error], or one it wraps, asks of the person at [sourceId]; null when it is nothing the app can lead to. */
    fun fix(error: Throwable, sourceId: Long): SourceFix?
}

/** An error whose message is already written for the user, by whoever caught what went wrong behind it. */
interface WordedError

package app.katari.entry.interactions.source

import eu.kanade.tachiyomi.source.entry.SignInRequiredException

/** The sign-in this error, or one it wraps, says its source needs before it answers; null when it says none. */
fun Throwable.sourceSignIn(): SignInRequiredException? {
    return generateSequence(this) { it.cause }.firstNotNullOfOrNull { it as? SignInRequiredException }
}

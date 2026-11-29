package app.katari.entry.interactions.anime.introtimes

import app.katari.domain.app.AppIdentity
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import logcat.LogPriority
import logcat.asLog
import logcat.logcat
import tachiyomi.core.common.Constants
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

/** What [service] answered [block] with, or why it gave no answer. */
internal inline fun <T> askOnline(service: String, block: () -> T): OnlineAnswer<T> = try {
    OnlineAnswer.Answered(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    logcat("IntroTimes", LogPriority.WARN) { "Couldn't ask $service for intro times\n${e.asLog()}" }
    // OkHttp fails with an IOException only when the service can't be talked to; an HTTP error status or an answer
    // that doesn't parse means it was reached and is failing.
    OnlineAnswer.Failed(IntroTimesFailure(service, reached = e !is IOException))
}

internal sealed interface OnlineAnswer<out T> {
    data class Answered<T>(val value: T) : OnlineAnswer<T>
    data class Failed(val failure: IntroTimesFailure) : OnlineAnswer<Nothing>
}

/**
 * Why [service], named as it names itself, gave no answer: [reached] is false when it couldn't be connected to, true
 * when it answered with an error.
 */
internal data class IntroTimesFailure(val service: String, val reached: Boolean)

internal fun <T> OnlineAnswer<T>.answerOrNull(): T? = (this as? OnlineAnswer.Answered)?.value

internal val OnlineAnswer<*>.failure: IntroTimesFailure? get() = (this as? OnlineAnswer.Failed)?.failure

internal inline fun <T> OnlineAnswer<T>.answerOr(onFailure: (IntroTimesFailure) -> T): T = when (this) {
    is OnlineAnswer.Answered -> value
    is OnlineAnswer.Failed -> onFailure(failure)
}

/**
 * How Katari names itself to Wikidata and TVmaze. Wikimedia's policy asks clients for a name and a way to reach their
 * makers, and the app's usual header poses as a browser.
 */
@Inject
@SingleIn(AppScope::class)
internal class IntroTimesUserAgent(appIdentity: AppIdentity) {
    val value = "Katari/v${appIdentity.versionName} (${Constants.URL_REPOSITORY})"
}

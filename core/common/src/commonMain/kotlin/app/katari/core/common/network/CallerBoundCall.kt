package app.katari.core.common.network

import eu.kanade.tachiyomi.network.awaitSuccess
import kotlinx.coroutines.InternalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import okhttp3.Call
import okhttp3.Response

/**
 * [awaitSuccess] for a response whose body the caller reads after this returns, where cancelling the caller no longer
 * reaches the call. Cancelling the caller cancels the call too, failing a read stalled on the connection at once
 * instead of at the read timeout.
 */
@OptIn(InternalCoroutinesApi::class)
suspend fun Call.awaitSuccessForCaller(): Response {
    currentCoroutineContext()[Job]?.invokeOnCompletion(onCancelling = true) { if (it != null) cancel() }
    return awaitSuccess()
}

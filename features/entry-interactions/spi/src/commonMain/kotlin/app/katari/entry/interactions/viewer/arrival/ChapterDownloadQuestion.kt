package app.katari.entry.interactions.viewer.arrival

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Asks the person in front of a viewer, which shows a [ChapterDownloadDialog] of it while there is an [asked]. */
class ChapterDownloadQuestion : ChapterDownloadConsent {
    private val mutableAsked = MutableStateFlow<ChapterDownloadRequest?>(null)
    val asked: StateFlow<ChapterDownloadRequest?> = mutableAsked.asStateFlow()

    @Volatile
    private var answer = CompletableDeferred<Boolean>()

    override suspend fun isGiven(request: ChapterDownloadRequest): Boolean {
        val answer = CompletableDeferred<Boolean>()
        this.answer = answer
        mutableAsked.value = request
        return try {
            answer.await()
        } finally {
            // The viewer may have gone on to another chapter meanwhile, whose question stays
            if (this.answer === answer) mutableAsked.value = null
        }
    }

    fun answer(isGiven: Boolean) {
        val _ = answer.complete(isGiven)
    }
}

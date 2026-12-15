package app.katari.image.enhancement.ui.status

import app.katari.image.enhancement.api.ImageEnhancementFeature
import app.katari.image.enhancement.api.preparation.ImageEnhancementPreparation
import app.katari.image.enhancement.api.provider.ImageEnhancementDisclosure
import app.katari.image.enhancement.api.provider.ImageEnhancementProviderId
import app.katari.image.enhancement.api.result.ImageEnhancementExecution
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update

/**
 * What keeps enhancing waiting on the user, and the user's answers. Enhancing that a preparation or an execution
 * holds up, as [heldBy] tells, reports it to [report] and runs again each time [attempts] counts up, which [retry]
 * and [allow] do.
 */
class ImageEnhancementHolds(private val feature: ImageEnhancementFeature) {
    private val holds = MutableStateFlow<ImageEnhancementHold?>(null)
    private val declined = MutableStateFlow<ImageEnhancementDisclosure?>(null)
    private val counter = MutableStateFlow(0)

    val hold: StateFlow<ImageEnhancementHold?> = holds
    val attempts: StateFlow<Int> = counter

    /** The disclosure to ask about now: the one enhancing waits for, unless the user turned it down since. */
    val asking: Flow<ImageEnhancementDisclosure?> = combine(holds, declined) { hold, declined ->
        (hold as? ImageEnhancementHold.Disclosure)?.disclosure?.takeIf { it != declined }
    }

    fun heldBy(preparation: ImageEnhancementPreparation): ImageEnhancementHold? =
        (preparation as? ImageEnhancementPreparation.DisclosureRequired)?.disclosure?.let { disclosure ->
            provider(disclosure.provider)?.let { ImageEnhancementHold.Disclosure(it, disclosure) }
        }

    fun heldBy(execution: ImageEnhancementExecution): ImageEnhancementHold? =
        (execution as? ImageEnhancementExecution.Unreachable)?.let { result ->
            provider(result.provider)?.let { ImageEnhancementHold.Unreachable(it) }
        }

    fun report(hold: ImageEnhancementHold) {
        holds.value = hold
    }

    /** Forgets the hold without running again, as when another upscaling is chosen. */
    fun clear() {
        holds.value = null
    }

    fun retry() {
        holds.value = null
        counter.update { it + 1 }
    }

    suspend fun allow(disclosure: ImageEnhancementDisclosure) {
        feature.acknowledge(disclosure)
        retry()
    }

    fun decline(disclosure: ImageEnhancementDisclosure) {
        declined.value = disclosure
    }

    /** Answers the hold from where it shows: asks about a disclosure again, or retries a server that didn't answer. */
    fun resolve() {
        when (holds.value) {
            is ImageEnhancementHold.Disclosure -> declined.value = null
            is ImageEnhancementHold.Unreachable -> retry()
            null -> Unit
        }
    }

    private fun provider(id: ImageEnhancementProviderId) = feature.providers.firstOrNull { it.id == id }
}

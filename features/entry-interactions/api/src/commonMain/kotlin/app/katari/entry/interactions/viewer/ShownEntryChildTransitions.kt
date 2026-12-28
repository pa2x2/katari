package app.katari.entry.interactions.viewer

import androidx.compose.runtime.mutableStateSetOf

/**
 * The boundaries whose transition a reader has had on screen, which it keeps from then on: a transition shown while its
 * destination loads would otherwise vanish in front of the reader once the destination is there. Boundaries go by the
 * children's [idOf], as the children themselves are replaced when their details change.
 */
class ShownEntryChildTransitions<T>(private val idOf: (T) -> Long?) {
    private val boundaries = mutableStateSetOf<Set<Long?>>()

    fun add(transition: EntryChildTransition<T>) {
        transition.boundary?.let(boundaries::add)
    }

    operator fun contains(transition: EntryChildTransition<T>): Boolean = transition.boundary in boundaries

    /** The same from either side; null at an end, which has no destination to load. */
    private val EntryChildTransition<T>.boundary: Set<Long?>?
        get() = to?.let { setOf(idOf(from), idOf(it)) }
}

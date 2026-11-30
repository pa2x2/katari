package tachiyomi.domain.category.interactor

import dev.zacsweers.metro.Inject
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.category.repository.CategoryRepository
import tachiyomi.domain.library.model.LibrarySort
import tachiyomi.domain.library.model.plus
import tachiyomi.domain.library.model.sort
import tachiyomi.domain.library.random.LibraryShuffles
import tachiyomi.domain.library.random.libraryRandomOrderScope
import tachiyomi.domain.library.service.LibraryPreferences

/** Sets the sort of [Category] while categories are sorted separately, and of the whole library otherwise. */
@Inject
class SetSortModeForCategory(
    private val preferences: LibraryPreferences,
    private val categoryRepository: CategoryRepository,
    private val shuffles: LibraryShuffles,
) {

    /** Choosing Random draws a new order, even when it already is the sort. */
    suspend fun await(category: Category?, type: LibrarySort.Type, direction: LibrarySort.Direction) {
        val target = category?.let { categoryRepository.get(it.id) }
        write(target, current(target).copy(type = type, direction = direction))
        if (type == LibrarySort.Type.Random) {
            shuffles.draw(preferences, libraryRandomOrderScope(target, preferences.categorizedDisplaySettings.get()))
        }
    }

    /** A new reshuffle counts from now: a week from now for Every week, the next start for Each time Katari starts. */
    suspend fun setReshuffle(category: Category?, reshuffle: LibrarySort.Reshuffle) {
        val target = category?.let { categoryRepository.get(it.id) }
        shuffles.startOver(preferences, libraryRandomOrderScope(target, preferences.categorizedDisplaySettings.get()))
        write(target, current(target).copy(reshuffle = reshuffle))
    }

    private fun current(category: Category?): LibrarySort =
        if (category != null && preferences.categorizedDisplaySettings.get()) {
            category.sort
        } else {
            preferences.sortingMode.get()
        }

    private suspend fun write(category: Category?, sort: LibrarySort) {
        val flags = (category?.flags ?: 0) + sort
        if (category != null && preferences.categorizedDisplaySettings.get()) {
            categoryRepository.updateFlags(categoryId = category.id, flags = flags)
        } else {
            preferences.sortingMode.set(sort)
            categoryRepository.updateAllFlags(flags)
        }
    }
}

package app.katari.upgrade.migrations

import app.katari.profiles.core.ProfileConstants
import app.katari.upgrade.Migration
import app.katari.upgrade.MigrationContext
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.library.random.LIBRARY_WIDE_RANDOM_ORDER
import tachiyomi.domain.library.random.LibraryRandomOrder
import tachiyomi.domain.library.random.LibraryRandomOrders
import tachiyomi.domain.library.service.LibraryPreferences
import kotlin.time.Clock

/**
 * Random sorts used to share one seed across the library; each category now keeps its own order. Every order starts
 * from the old seed, so a library sorted by Random shows the same order after the update.
 */
class LibraryRandomOrdersMigration : Migration {
    override val version: Float = 115f

    override suspend fun invoke(migrationContext: MigrationContext): Boolean = withIOContext {
        val profileIds = migrationContext.profileDatabase.getProfiles(includeArchived = true).map { it.id }
            .ifEmpty { listOf(ProfileConstants.DEFAULT_PROFILE_ID) }
        val now = Clock.System.now().toEpochMilliseconds()

        profileIds.forEach { profileId ->
            val store = migrationContext.profileStore.profileStore(profileId)
            val oldSeed = store.getInt(OLD_SEED_KEY, 0)
            if (!oldSeed.isSet()) return@forEach
            val order = LibraryRandomOrder(oldSeed.get(), drawnAt = now)
            val scopes =
                migrationContext.getCategories.awaitForProfile(profileId).map { it.id } + LIBRARY_WIDE_RANDOM_ORDER
            LibraryPreferences(store).randomOrders.set(LibraryRandomOrders(scopes.associateWith { order }))
            oldSeed.delete()
        }

        return@withIOContext true
    }

    private companion object {
        const val OLD_SEED_KEY = "library_random_sort_seed"
    }
}

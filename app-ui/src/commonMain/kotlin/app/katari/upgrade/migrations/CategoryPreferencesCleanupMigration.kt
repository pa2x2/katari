package app.katari.upgrade.migrations

import app.katari.upgrade.Migration
import app.katari.upgrade.MigrationGraph
import tachiyomi.core.common.util.lang.withIOContext

class CategoryPreferencesCleanupMigration : Migration {
    override val name = "category_preferences_cleanup"
    override val version = 10

    override suspend fun invoke(graph: MigrationGraph) = withIOContext {
        val libraryPreferences = graph.libraryPreferences
        val downloadPreferences = graph.downloadPreferences

        val getCategories = graph.getCategories
        val allCategories = getCategories.await().map { it.id.toString() }.toSet()

        val defaultCategory = libraryPreferences.defaultCategory.get()
        if (defaultCategory.toString() !in allCategories) {
            libraryPreferences.defaultCategory.delete()
        }

        val categoryPreferences = listOf(
            downloadPreferences.removeExcludeCategories,
            downloadPreferences.downloadNewEntryChapterCategories,
            downloadPreferences.downloadNewEntryChapterCategoriesExclude,
        )
        categoryPreferences.forEach { preference ->
            val ids = preference.get()
            val garbageIds = ids.minus(allCategories)
            if (garbageIds.isEmpty()) return@forEach
            preference.set(ids.minus(garbageIds))
        }
    }
}

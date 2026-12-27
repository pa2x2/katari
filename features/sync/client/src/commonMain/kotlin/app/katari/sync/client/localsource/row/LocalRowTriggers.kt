package app.katari.sync.client.localsource.row

import app.katari.data.database.TemporarySchemaPart
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import tachiyomi.domain.source.identity.LOCAL_SOURCE_ID

/**
 * TEMP triggers that note the entries of the local source whose rows are new here, or changed what keys them, for
 * [LocalTitleRows]. They note nothing while sync is off, as capture's triggers do.
 */
@ContributesTo(AppScope::class)
@BindingContainer
object LocalRowTriggers {
    internal val statements: List<String> = listOf(
        trigger("entry_insert", "INSERT ON main.entries", entry = "NEW._id", "NEW.source = $LOCAL_SOURCE_ID"),
        trigger(
            "entry_update",
            "UPDATE OF favorite, profile_id, url ON main.entries",
            entry = "NEW._id",
            "NEW.source = $LOCAL_SOURCE_ID",
            changed("favorite", "profile_id", "url"),
        ),
        trigger("chapter_insert", "INSERT ON main.chapters", entry = "NEW.entry_id", CHAPTER_IS_LOCAL),
        trigger(
            "chapter_update",
            "UPDATE OF url ON main.chapters",
            entry = "NEW.entry_id",
            CHAPTER_IS_LOCAL,
            changed("url"),
        ),
    )

    @Provides
    @IntoSet
    fun schemaPart(): TemporarySchemaPart = TemporarySchemaPart(statements)

    private fun changed(vararg columns: String) =
        columns.joinToString(" OR ", prefix = "(", postfix = ")") { "OLD.$it IS NOT NEW.$it" }

    private fun trigger(name: String, event: String, entry: String, vararg conditions: String): String {
        val enabled = "EXISTS (SELECT 1 FROM main.sync_state WHERE id = 0 AND enabled)"
        return """
            CREATE TEMP TRIGGER sync_local_source_$name
            AFTER $event
            FOR EACH ROW WHEN ${(listOf(enabled) + conditions).joinToString(" AND ")}
            BEGIN
                INSERT OR IGNORE INTO sync_local_source_touched(entry_id) VALUES ($entry);
            END
        """.trimIndent()
    }

    private const val CHAPTER_IS_LOCAL =
        "EXISTS (SELECT 1 FROM main.entries WHERE _id = NEW.entry_id AND source = $LOCAL_SOURCE_ID)"
}

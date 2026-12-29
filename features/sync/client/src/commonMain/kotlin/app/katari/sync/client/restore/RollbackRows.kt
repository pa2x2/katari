package app.katari.sync.client.restore

import app.cash.sqldelight.async.coroutines.await
import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.katari.sync.client.kind.profile.LocalProfileDeletion
import app.katari.sync.client.kind.profile.removeDeletedProfiles
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.backup.restore.RollbackScope
import tachiyomi.data.Database
import tachiyomi.data.DatabaseHandler

/**
 * The rows an account rollback ([RestoreStamping.rollBack]) gives up for the backup's. [empty] keeps a copy of every
 * row a restore can write, in tables of the same database, so [undoLeftOver] can undo a rollback that
 * didn't get through, in the next process too. The copies are made and dropped only here, so they are no part of the
 * schema.
 */
@Inject
class RollbackRows(
    private val driver: SqlDriver,
    private val handler: DatabaseHandler,
    private val profileDeletion: LocalProfileDeletion,
) {
    /**
     * Keeps the rows of the profiles [scope] names and empties what it says the backup fills again, inside the
     * caller's transaction.
     */
    internal suspend fun empty(database: Database, scope: RollbackScope) {
        val profileIds = scope.profileUuids.mapNotNull { uuid ->
            database.sync_applyQueries.profileId(uuid).awaitAsOneOrNull()
        }
        drop()
        run("CREATE TABLE $PROFILES AS SELECT _id, _id IN (${profileIds.joinToString()}) AS emptied FROM profiles")
        // Deleting a row cuts its record loose, which would pass the row put back for a new one
        run("CREATE TABLE $LINKS AS SELECT record_key, local_ref FROM sync_records WHERE local_ref IS NOT NULL")
        KEPT.forEach { run("CREATE TABLE ${it.copy} AS SELECT * FROM ${it.name} WHERE ${it.rows}") }
        with(database.sync_rollbackQueries) {
            if (scope.history) deleteHistory(profileIds)
            if (scope.chapters) {
                deleteProgress(profileIds)
                deleteSubtitleTimings(profileIds)
                deleteDownloadPreferences(profileIds)
                clearChapterMarks(profileIds)
            }
            if (scope.library) {
                // A backup without the library doesn't say which titles its categories hold
                if (scope.categories) {
                    deleteCategoryMemberships(profileIds)
                    deleteCategoryUpdateRules(profileIds)
                    deleteCategories(profileIds)
                }
                deleteMerges(profileIds)
                deleteExcludedScanlators(profileIds)
                deleteLanguageChoices(profileIds)
                deleteUpdateModes(profileIds)
                deleteViewerSettings(profileIds)
                deleteTranslationLanguages(profileIds)
                deleteNewChapterModes(profileIds)
                deletePlaybackPreferences(profileIds)
                deleteIntroTimesPicks(profileIds)
                deleteMediaMatchPicks(profileIds)
                leaveLibrary(profileIds)
            }
        }
    }

    /** Whether a rollback is under way or was cut off: a restore under way without the time its backup was made. */
    internal suspend fun isLeftOver(): Boolean {
        val state = handler.await { sync_stateQueries.get().awaitAsOne() }
        return state.restore_outbox_seq != null && state.restore_backup_created_at == null
    }

    /**
     * Puts back what a rollback that didn't get through gave up, if one is left. The rows are captured like any edit;
     * read again as they were, they leave nothing to send.
     *
     * The caller keeps sync runs away. A run calls it first, in case it is the first thing a process does: it would
     * write what other devices changed into rows that are about to be put back.
     */
    suspend fun undoLeftOver() {
        if (!isLeftOver()) return
        val added = handler.await(inTransaction = true) {
            putBack().also { sync_stateQueries.endRestore() }
        }
        removeDeletedProfiles(added)
        driver.notifyListeners(*KEPT.map(KeptTable::name).toTypedArray())
    }

    /**
     * Puts the kept rows back in place of what the rollback left, and removes the profiles it added. Titles and
     * chapters it added stay as browsing leaves them: outside the library, unread. Returns what removes the files and
     * settings of those profiles.
     */
    private suspend fun putBack(): List<suspend () -> Unit> {
        val added = texts("SELECT _id FROM profiles WHERE _id NOT IN (SELECT _id FROM $PROFILES)")
            .map { profileDeletion.deleteRows(it.toLong()) }
        // The other way round than they are put back, as each row goes before the ones it refers to
        KEPT.asReversed().filterNot { it.staysHere }.forEach { run("DELETE FROM ${it.name} WHERE ${it.rows}") }
        KEPT.forEach { table ->
            val columns = texts("SELECT name FROM pragma_table_info('${table.copy}')")
            if (table.staysHere) overwrite(table, columns) else insert(table, columns)
        }
        run(
            """
            UPDATE OR IGNORE sync_records SET local_ref = L.local_ref FROM $LINKS AS L
            WHERE L.record_key = sync_records.record_key AND sync_records.local_ref IS NULL
            """,
        )
        drop()
        return added
    }

    /** Forgets the kept rows, once the rollback is through, inside the caller's transaction. */
    internal suspend fun drop() {
        (KEPT.map(KeptTable::copy) + LINKS + PROFILES).forEach { run("DROP TABLE IF EXISTS $it") }
    }

    private suspend fun overwrite(table: KeptTable, columns: List<String>) {
        val name = table.name
        run("UPDATE $name SET ${table.whenAdded} WHERE ${table.rows} AND _id NOT IN (SELECT _id FROM ${table.copy})")
        run(
            """
            UPDATE $name SET ${columns.joinToString { "$it = K.$it" }}
            FROM ${table.copy} AS K
            WHERE K._id = $name._id
            AND (${columns.joinToString { "$name.$it" }}) IS NOT (${columns.joinToString { "K.$it" }})
            """,
        )
    }

    /** Leaves out a row that refers to one deleted meanwhile, such as a chapter a refresh no longer lists. */
    private suspend fun insert(table: KeptTable, columns: List<String>) {
        val references = texts(
            """
            SELECT '("' || "from" || '" IS NULL OR "' || "from" || '" IN (SELECT "' || "to" || '" FROM ' || "table" || '))'
            FROM pragma_foreign_key_list('${table.name}')
            """,
        )
        val names = columns.joinToString()
        run(
            "INSERT INTO ${table.name}($names) SELECT $names FROM ${table.copy} " +
                "WHERE ${references.joinToString(" AND ")}",
        )
    }

    private suspend fun run(sql: String) {
        driver.await(null, sql, 0)
    }

    private suspend fun texts(sql: String): List<String> = driver.executeQuery(
        identifier = null,
        sql = sql,
        mapper = { cursor ->
            QueryResult.AsyncValue {
                buildList { while (cursor.next().await()) add(checkNotNull(cursor.getString(0))) }
            }
        },
        parameters = 0,
    ).await()

    /**
     * A table whose [rows] of the emptied profiles are kept. Titles and chapters stay in their tables, as rows kept
     * elsewhere, such as covers, belong to them ([staysHere]): the ones a rollback added become as [whenAdded] says.
     */
    private class KeptTable(val name: String, val rows: String, val whenAdded: String? = null) {
        val copy = "sync_rollback_$name"
        val staysHere = whenAdded != null
    }

    private companion object {
        const val PROFILES = "sync_rollback_profiles"
        const val LINKS = "sync_rollback_links"
        const val EMPTIED = "(SELECT _id FROM $PROFILES WHERE emptied)"
        const val OF_PROFILE = "profile_id IN $EMPTIED"
        const val OF_ENTRY = "entry_id IN (SELECT _id FROM entries WHERE $OF_PROFILE)"

        /** Each after the ones its rows refer to. */
        val KEPT = listOf(
            KeptTable("entries", OF_PROFILE, whenAdded = "favorite = 0, library_pinned = 0"),
            KeptTable("chapters", OF_ENTRY, whenAdded = "read = 0, bookmark = 0"),
            // The uncategorized category (id 0) is the app's own
            KeptTable("categories", "$OF_PROFILE AND _id > 0"),
            KeptTable("category_update_rules", OF_PROFILE),
            KeptTable("entries_categories", OF_PROFILE),
            KeptTable("merged_entries", OF_PROFILE),
            KeptTable("excluded_scanlators", OF_PROFILE),
            KeptTable("entry_language_choices", OF_ENTRY),
            KeptTable("entry_update_modes", OF_ENTRY),
            KeptTable("viewer_setting_overrides", OF_ENTRY),
            KeptTable("download_preferences", OF_ENTRY),
            KeptTable("entry_translation_languages", OF_ENTRY),
            KeptTable("entry_new_chapter_modes", OF_ENTRY),
            KeptTable("playback_preferences", OF_ENTRY),
            KeptTable("intro_times_matches", OF_ENTRY),
            KeptTable("media_matches", OF_ENTRY),
            KeptTable("history", OF_ENTRY),
            KeptTable("entry_progress_state", OF_ENTRY),
            KeptTable(
                "episode_subtitle_timings",
                "chapter_id IN (SELECT _id FROM chapters WHERE $OF_ENTRY)",
            ),
        )
    }
}

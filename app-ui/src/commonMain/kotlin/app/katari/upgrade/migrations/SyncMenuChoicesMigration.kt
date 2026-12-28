package app.katari.upgrade.migrations

import app.katari.sync.client.setting.scope.PreferenceScopes
import app.katari.upgrade.Migration
import app.katari.upgrade.MigrationGraph
import tachiyomi.core.common.preference.minusAssign
import tachiyomi.core.common.preference.plusAssign

/**
 * Settings that sync or stay with others used to be chosen alone. One this device kept to itself keeps the others with
 * it, rather than starting to sync.
 */
class SyncMenuChoicesMigration : Migration {
    override val name = "sync_menu_choices"
    override val version = 129

    override suspend fun invoke(graph: MigrationGraph) {
        val preferences = graph.syncPreferences
        preferences.settingsOff.get().forEach { key ->
            val menu = PreferenceScopes.markOf(key)?.menu ?: return@forEach
            preferences.menusOff += menu.name
            preferences.settingsOff -= key
        }
    }
}

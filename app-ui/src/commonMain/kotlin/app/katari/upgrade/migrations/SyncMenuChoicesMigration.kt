package app.katari.upgrade.migrations

import app.katari.sync.client.setting.scope.PreferenceScopes
import app.katari.upgrade.Migration
import app.katari.upgrade.MigrationContext
import tachiyomi.core.common.preference.minusAssign
import tachiyomi.core.common.preference.plusAssign

/**
 * Settings that sync or stay with others used to be chosen alone. One this device kept to itself keeps the others with
 * it, rather than starting to sync.
 */
class SyncMenuChoicesMigration : Migration {
    override val version: Float = 129f

    override suspend fun invoke(migrationContext: MigrationContext): Boolean {
        val preferences = migrationContext.syncPreferences
        preferences.settingsOff.get().forEach { key ->
            val menu = PreferenceScopes.markOf(key)?.menu ?: return@forEach
            preferences.menusOff += menu.name
            preferences.settingsOff -= key
        }
        return true
    }
}

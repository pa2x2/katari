package eu.kanade.tachiyomi.ui.browse.migration.search

import cafe.adriel.voyager.navigator.Navigator

/** A screen that moves series itself and opens the search only to have a match picked for one of them. */
interface MigrationMatchReceiver {
    fun receiveMatch(current: Long, target: Long)
}

/** Goes back to the screen that opened the search with the match it asked for; false when none did. */
internal fun Navigator.returnMatch(current: Long, target: Long): Boolean {
    val receiver = items.lastOrNull { it is MigrationMatchReceiver } ?: return false
    (receiver as MigrationMatchReceiver).receiveMatch(current, target)
    popUntil { it === receiver }
    return true
}

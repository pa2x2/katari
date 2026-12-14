package app.katari.entry.interactions.chapterwork

import tachiyomi.core.common.preference.Preference

/** When one kind works on chapters without the user queuing each one, and when that work may run. */
interface EntryChapterWorkPreferences {
    /** Chapters that automatic download fetches are worked on as well, for series that follow the library's rules. */
    val newChapters: Preference<Boolean>

    /** How many unread chapters after the one being read are worked on ahead; 0 turns it off. */
    val aheadWhileReading: Preference<Int>

    val onlyWhileCharging: Preference<Boolean>

    /** Chapters whose work sends data over the network wait for Wi-Fi; null for a kind that never does. */
    val onlyOverWifi: Preference<Boolean>?

    /** Whether the user paused this kind, which stays paused across restarts until resumed. */
    val queuePaused: Preference<Boolean>
}

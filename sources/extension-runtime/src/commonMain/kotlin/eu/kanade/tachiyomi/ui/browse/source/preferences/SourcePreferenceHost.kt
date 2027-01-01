package eu.kanade.tachiyomi.ui.browse.source.preferences

import app.katari.core.platform.PlatformContext
import kotlinx.coroutines.flow.StateFlow

/** Opens sources' settings for the settings screen. */
interface SourcePreferenceHosts {
    /** Null when [sourceId] has no settings to show; the caller releases the host when its screen leaves. */
    fun open(sourceId: Long, context: PlatformContext): SourcePreferenceHost?
}

/** One source's settings while a screen shows them. */
interface SourcePreferenceHost {
    /** Moves on every change, so readers take fresh [sections] when a listener edits other preferences too. */
    val revision: StateFlow<Int>

    /**
     * What the source's own code failed with while listing its settings or taking the latest change; null when it didn't.
     * A failure on a text goes to whoever [entered][SourcePreferenceNode.Text.enter] it instead.
     */
    val failure: StateFlow<Throwable?>

    fun sections(): List<SourcePreferenceSection>

    fun release()
}

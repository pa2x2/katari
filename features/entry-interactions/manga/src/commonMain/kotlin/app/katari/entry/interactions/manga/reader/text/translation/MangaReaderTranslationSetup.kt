package app.katari.entry.interactions.manga.reader.text.translation

import androidx.compose.runtime.Composable
import app.katari.entry.interactions.manga.reader.text.session.MangaReaderTextSession
import app.katari.entry.translation.ui.setup.EntryTranslateGroup
import app.katari.entry.translation.ui.setup.EntryTranslateSetupController
import app.katari.entry.translation.ui.setup.EntryTranslateSetupPurpose
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * The list of what translating the pages on screen still needs, over the reader. Once it is settled, [session] goes on
 * with the choices made there.
 *
 * @param chapter the chapter on screen, null while it loads.
 * @param onSettled gets the engine the chapter keeps for itself, null when it uses the profile's.
 */
internal class MangaReaderTranslationSetup(
    private val scope: CoroutineScope,
    private val session: MangaReaderTextSession,
    private val controller: EntryTranslateSetupController,
    private val chapter: () -> EntryTranslateGroup?,
    private val onSettled: (EntryTranslateGroup) -> Unit,
) {
    private var opening: Job? = null

    init {
        scope.launch { controller.fixes.collect { if (controller.sheet.value == null) session.resume() } }
    }

    @Composable
    fun Overlay() = controller.Overlay()

    /**
     * Opens the list as soon as a page turns out to need something, after the person turned translation on. Pages with a
     * stored translation need nothing, so it can't be known before.
     */
    fun openWhenNeeded() = open {
        session.state.first { !it.active || it.needsSetup }.needsSetup
    }

    fun open() = open { true }

    private fun open(needed: suspend () -> Boolean) {
        opening?.cancel()
        opening = scope.launch {
            if (!needed()) return@launch
            val group = chapter() ?: return@launch
            val settled = controller.settle(setOf(group), EntryTranslateSetupPurpose.Translate) ?: return@launch
            onSettled(settled.keys.single())
            session.resume()
        }
    }
}

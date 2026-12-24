package eu.kanade.tachiyomi.ui.entry.translation

import androidx.compose.runtime.Composable
import app.katari.entry.translation.ui.newchapters.NewChapterTranslationSetup
import app.katari.entry.translation.ui.newchapters.TranslationNotSetUpRow
import eu.kanade.tachiyomi.ui.entry.chapterwork.NewChapterWorkSetup
import kotlinx.coroutines.flow.StateFlow
import tachiyomi.domain.entry.model.Entry

/** [setup] as one kind of chapter work's. */
internal class NewChapterTranslationWorkSetup(private val setup: NewChapterTranslationSetup) : NewChapterWorkSetup {
    override val missing: StateFlow<Boolean> get() = setup.missing

    override fun watch(entries: List<Entry>) = setup.watch(entries)

    override fun open(entries: List<Entry>) = setup.open(entries)

    @Composable
    override fun MissingRow(onSetUp: () -> Unit) = TranslationNotSetUpRow(onSetUp)

    @Composable
    override fun Overlay() = setup.Overlay()
}

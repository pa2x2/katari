package app.katari.entry.interactions.manga.runtime

import android.content.Context
import app.katari.entry.interactions.reader.window.MangaReaderDestination
import app.katari.entry.interactions.reader.window.MangaReaderRequest
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import eu.kanade.tachiyomi.ui.reader.ReaderActivity

/** Android shows the manga reader in an activity of its own. */
@ContributesTo(AppScope::class)
@BindingContainer
object MangaReaderActivityBindings {
    @Provides
    fun destination(): MangaReaderDestination = ReaderActivityDestination
}

private object ReaderActivityDestination : MangaReaderDestination {
    override fun open(context: Context, request: MangaReaderRequest) {
        context.startActivity(ReaderActivity.newIntent(context, request))
    }
}

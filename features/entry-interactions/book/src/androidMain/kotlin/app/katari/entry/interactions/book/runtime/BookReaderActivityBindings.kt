package app.katari.entry.interactions.book.runtime

import android.content.Context
import app.katari.entry.interactions.book.reader.BookReaderActivity
import app.katari.entry.interactions.reader.window.BookReaderDestination
import app.katari.entry.interactions.reader.window.BookReaderWindowRequest
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides

/** Android shows the book reader in an activity of its own. */
@ContributesTo(AppScope::class)
@BindingContainer
object BookReaderActivityBindings {
    @Provides
    fun destination(): BookReaderDestination = BookReaderActivityDestination
}

private object BookReaderActivityDestination : BookReaderDestination {
    override fun open(context: Context, request: BookReaderWindowRequest) {
        context.startActivity(BookReaderActivity.newIntent(context, request))
    }
}

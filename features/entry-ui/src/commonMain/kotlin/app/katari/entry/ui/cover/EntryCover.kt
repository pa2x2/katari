package app.katari.entry.ui.cover

import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import app.katari.entry.ui.resources.Res
import app.katari.entry.ui.resources.cover_error
import app.katari.presentation.kit.content.CoverBacking
import app.katari.presentation.kit.content.CoverFrame
import app.katari.presentation.kit.content.CoverLettering
import app.katari.presentation.kit.content.coverFrame
import app.katari.presentation.kit.content.rememberArtworkPlaceholder
import app.katari.presentation.kit.content.rememberTitleCover
import app.katari.presentation.kit.content.shape
import app.katari.presentation.kit.pointer.pressable
import coil3.compose.AsyncImage
import eu.kanade.tachiyomi.source.entry.EntryItemOrientation
import org.jetbrains.compose.resources.painterResource
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

enum class EntryCover(val ratio: Float) {
    Square(1f / 1f),
    Book(2f / 3f),
    LibraryWide(4f / 3f),
    Wide(16f / 9f),
    ;

    /**
     * The cover in [frame]. A cover fit inside its frame ([ContentScale.Fit]) is letterboxed; a [raised] one casts a
     * shadow, such as the cover at the top of an entry. One that is missing or doesn't load is drawn from the entry's
     * [title] with [lettering] on it.
     *
     * @param onSettled called once the cover shows, with whether it is the one drawn from the title.
     */
    @Composable
    operator fun invoke(
        data: Any?,
        title: String,
        modifier: Modifier = Modifier,
        contentDescription: String? = null,
        frame: CoverFrame = CoverFrame.Cover,
        contentScale: ContentScale = ContentScale.Crop,
        raised: Boolean = false,
        lettering: CoverLettering = CoverLettering.Initial,
        onSettled: ((isDrawnFromTitle: Boolean) -> Unit)? = null,
        onClick: (() -> Unit)? = null,
    ) {
        AsyncImage(
            model = data,
            placeholder = rememberArtworkPlaceholder(),
            error = rememberEntryTitleCover(title, lettering),
            onSuccess = onSettled?.let { { _ -> it(false) } },
            onError = onSettled?.let { { _ -> it(true) } },
            contentDescription = contentDescription,
            modifier = modifier
                .aspectRatio(ratio)
                .coverFrame(
                    frame = frame,
                    backing = if (contentScale == ContentScale.Fit) CoverBacking.Letterbox else CoverBacking.None,
                    raised = raised,
                )
                .pressable(onClick = onClick, role = Role.Button, shape = frame.shape()),
            contentScale = contentScale,
        )
    }
}

/** The cover of an entry without one, drawn from its [title]. */
@Composable
internal fun rememberEntryTitleCover(title: String, lettering: CoverLettering): Painter =
    rememberTitleCover(title.ifBlank { stringResource(MR.strings.unknown_title) }, lettering)

/** What stands in for an icon that can't be loaded or an entry that wasn't found. */
@Composable
fun coverErrorPainter(): Painter = painterResource(Res.drawable.cover_error)

fun EntryItemOrientation.toGridCoverType(): EntryCover {
    return when (this) {
        EntryItemOrientation.VERTICAL -> EntryCover.Book
        EntryItemOrientation.HORIZONTAL -> EntryCover.Wide
    }
}

fun EntryItemOrientation.toLibraryGridCoverType(): EntryCover {
    return when (this) {
        EntryItemOrientation.VERTICAL -> EntryCover.Book
        EntryItemOrientation.HORIZONTAL -> EntryCover.LibraryWide
    }
}

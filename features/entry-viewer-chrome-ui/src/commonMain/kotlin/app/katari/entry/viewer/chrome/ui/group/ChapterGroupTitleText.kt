package app.katari.entry.viewer.chrome.ui.group

import androidx.compose.runtime.Composable
import tachiyomi.domain.entry.model.ChapterGroupTitle
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** A chapter group's heading, a volume's in the app's language, such as "Volume 3". */
@Composable
fun chapterGroupTitle(title: ChapterGroupTitle): String = when (title) {
    is ChapterGroupTitle.Named -> title.title
    is ChapterGroupTitle.Volume -> stringResource(MR.strings.chapter_volume, title.volume)
}

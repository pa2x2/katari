package eu.kanade.presentation.entry.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.Help
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.list.RowGroupNote
import app.katari.presentation.kit.theme.KatariTheme
import eu.kanade.presentation.browse.components.localSourceGuide
import eu.kanade.presentation.entry.entryTypePresentation
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** Stands in the empty chapter list of a Local source title of [type]: how its folder has to be filled. */
@Composable
internal fun LocalChaptersMissing(type: EntryType) {
    Column {
        RowGroupNote(stringResource(type.entryTypePresentation().noLocalChildrenLabel))
        Button(
            label = stringResource(MR.strings.local_source_help_guide),
            onClick = localSourceGuide(),
            modifier = Modifier.padding(horizontal = KatariTheme.spacing.l),
            style = ButtonStyle.Text,
            icon = MaterialSymbols.AutoMirroredRounded.Help,
        )
    }
}

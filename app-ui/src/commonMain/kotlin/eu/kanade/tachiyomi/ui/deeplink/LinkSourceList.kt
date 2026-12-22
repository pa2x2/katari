package eu.kanade.tachiyomi.ui.deeplink

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.list.rowGroupItems
import eu.kanade.presentation.browse.components.BaseSourceItem
import tachiyomi.domain.source.model.Source

/** The sources that recognise a link, to pick the one that opens it. */
@Composable
internal fun LinkSourceList(sources: List<Source>, contentPadding: PaddingValues, onClick: (Source) -> Unit) {
    RowList(contentPadding = contentPadding) {
        rowGroupItems(sources, key = Source::id) { source ->
            BaseSourceItem(source = source, onClickItem = { onClick(source) })
        }
    }
}

package eu.kanade.tachiyomi.ui.browse.feed

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Devices
import app.katari.presentation.kit.chip.FloatingNote
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Says the feed is loading its way to where the person went on another device, while it shows what it had: catching
 * up with a place many pages further can take a while.
 */
@Composable
internal fun FeedCatchingUpNote(modifier: Modifier = Modifier) {
    FloatingNote(
        text = stringResource(MR.strings.browse_feed_catching_up),
        icon = MaterialSymbols.Rounded.Devices,
        modifier = modifier,
    )
}

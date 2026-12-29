package app.katari.sync.ui.link

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Keyboard
import cafe.adriel.voyager.core.screen.Screen
import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.*

/**
 * How a new device takes a linked device's code (D051), and the [label] and [icon] of the way in. [screen] takes the
 * server address the code is likely for, which is filled in where the code is typed.
 */
internal class LinkCodeEntry(
    val label: StringResource,
    val icon: ImageVector,
    val screen: (address: String?) -> Screen,
)

internal val TypedLinkCode = LinkCodeEntry(
    label = MR.strings.sync_enter_code,
    icon = MaterialSymbols.Rounded.Keyboard,
    screen = { EnterCodeScreen(givenAddress = it) },
)

/** The camera's scanner on a device with one to point, and otherwise [TypedLinkCode]. */
@Composable
internal expect fun rememberLinkCodeEntry(): LinkCodeEntry

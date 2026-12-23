package app.katari.presentation.kit.sheet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.ArrowBack
import app.katari.icons.materialsymbols.rounded.Close
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.field.isSoftKeyboardVisible
import app.katari.presentation.kit.list.rememberRowSettingMark
import app.katari.presentation.kit.menu.OverflowMenu
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import tachiyomi.core.common.preference.Preference
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The title row of an [OverlayDrawer], with an optional overflow [menu] before the close button. A page opened inside
 * the drawer passes [onBack], whose button takes the place of [icon]. [setting] is the setting the whole drawer chooses,
 * such as where a viewer shows its tools, whose mark the app shows after the title.
 * While the on-screen keyboard is open the row steps aside: on a phone in landscape the keyboard leaves the drawer less
 * room than the row and one row of content, and the field being typed in needs it. It is back once the keyboard closes.
 */
@Composable
fun OverlayDrawerHeader(
    title: String,
    icon: ImageVector,
    closeDescription: String,
    onClose: () -> Unit,
    menu: (@Composable ColumnScope.(close: () -> Unit) -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    setting: Preference<*>? = null,
) {
    if (isSoftKeyboardVisible()) return
    val mark = rememberRowSettingMark(setting, title, TextRole.SectionTitle, suffix = null)
    val spacing = KatariTheme.spacing
    Row(
        modifier = mark.rowModifier
            .fillMaxWidth()
            .padding(start = spacing.l, top = spacing.m, end = spacing.s, bottom = spacing.s),
        horizontalArrangement = Arrangement.spacedBy(spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(
                icon = MaterialSymbols.AutoMirroredRounded.ArrowBack,
                contentDescription = stringResource(MR.strings.action_back),
                onClick = onBack,
            )
        } else {
            Icon(imageVector = icon, contentDescription = null)
        }
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(spacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                modifier = Modifier.weight(1f, fill = false),
                role = TextRole.SectionTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            mark.titleSuffix?.invoke()
        }
        menu?.let { OverflowMenu(content = it) }
        IconButton(
            icon = MaterialSymbols.Rounded.Close,
            contentDescription = closeDescription,
            onClick = onClose,
        )
    }
}

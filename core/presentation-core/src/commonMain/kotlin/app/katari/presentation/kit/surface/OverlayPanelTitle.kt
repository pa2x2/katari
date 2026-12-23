package app.katari.presentation.kit.surface

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.list.RowTitle
import app.katari.presentation.kit.list.rememberRowSettingMark
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import tachiyomi.core.common.preference.Preference

/**
 * The title of an [OverlayPanel] that asks for something, such as a viewer's tools being arranged, with [icon] before it
 * and a [note] of what to do under it. The panel's own buttons close it; a panel with a close button takes
 * [OverlayDrawerHeader][app.katari.presentation.kit.sheet.OverlayDrawerHeader] instead. [setting] is the setting the
 * whole panel chooses, whose mark the app shows after the title.
 */
@Composable
fun OverlayPanelTitle(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    setting: Preference<*>? = null,
    note: (@Composable () -> Unit)? = null,
) {
    val mark = rememberRowSettingMark(setting, title, TextRole.SectionTitle, suffix = null)
    Row(
        modifier = modifier.then(mark.rowModifier),
        horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null)
        Column {
            RowTitle(title, mark.titleSuffix, role = TextRole.SectionTitle)
            note?.invoke()
        }
    }
}

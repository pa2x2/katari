package app.katari.presentation.kit.sheet

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.ArrowBack
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.list.RowTitle
import app.katari.presentation.kit.list.rememberRowSettingMark
import app.katari.presentation.kit.mascot.Pon
import app.katari.presentation.kit.mascot.PonFace
import app.katari.presentation.kit.menu.OverflowMenu
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import tachiyomi.core.common.preference.Preference
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * A sheet's title row, with optional [actions] such as a guide button and an overflow [menu] at its end, and in a side
 * sheet a close button after them. A page opened
 * inside the sheet passes [onBack], which leads the row with a back button. [subtitle] sums up the page under the
 * title, such as how many of its items are selected. A sheet that speaks for Katari itself, such as an app update,
 * leads its title with Pon making [mascot]. [titleSuffix] follows the title, such as the mark of what the sheet chooses
 * for one title. [setting] is the setting the whole sheet chooses, such as a language picker's, whose mark the app shows
 * after that.
 */
@Composable
fun SheetHeader(
    title: String,
    modifier: Modifier = Modifier,
    actions: (@Composable RowScope.() -> Unit)? = null,
    menu: (@Composable ColumnScope.(close: () -> Unit) -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    subtitle: String? = null,
    mascot: PonFace? = null,
    titleSuffix: (@Composable () -> Unit)? = null,
    setting: Preference<*>? = null,
) {
    val mark = rememberRowSettingMark(setting, title, TextRole.SheetTitle, titleSuffix)
    Row(
        modifier = modifier
            .then(mark.rowModifier)
            .fillMaxWidth()
            .padding(
                start = if (onBack != null) KatariTheme.spacing.xs else KatariTheme.spacing.rowInset,
                end = KatariTheme.spacing.xs,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(
                icon = MaterialSymbols.AutoMirroredRounded.ArrowBack,
                contentDescription = stringResource(MR.strings.action_back),
                onClick = onBack,
            )
        }
        mascot?.let { Pon(it, Modifier.padding(end = KatariTheme.spacing.m)) }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = KatariTheme.spacing.l),
        ) {
            if (mark.titleSuffix == null) {
                Text(text = title, role = TextRole.SheetTitle)
            } else {
                RowTitle(title, mark.titleSuffix, role = TextRole.SheetTitle)
            }
            subtitle?.let { Text(text = it, role = TextRole.Supporting) }
        }
        actions?.invoke(this)
        menu?.let { OverflowMenu(content = it) }
        SheetCloseButton()
    }
}

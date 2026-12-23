package eu.kanade.presentation.browse.components

import androidx.compose.runtime.Composable
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Delete
import app.katari.icons.materialsymbols.rounded.Download
import app.katari.icons.materialsymbols.rounded.Info
import app.katari.presentation.kit.menu.DropdownMenuItem
import eu.kanade.tachiyomi.extension.model.Extension
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun ExtensionMenuItems(
    extension: Extension,
    onInstall: (Extension.Available) -> Unit,
    onOpenInfo: (Extension.Installed) -> Unit,
    onUninstall: (Extension.Installed) -> Unit,
) {
    when (extension) {
        is Extension.Available -> DropdownMenuItem(
            label = stringResource(MR.strings.action_install),
            onClick = { onInstall(extension) },
            icon = MaterialSymbols.Rounded.Download,
        )
        is Extension.Installed -> {
            DropdownMenuItem(
                label = stringResource(MR.strings.label_extension_info),
                onClick = { onOpenInfo(extension) },
                icon = MaterialSymbols.Rounded.Info,
            )
            DropdownMenuItem(
                label = stringResource(MR.strings.action_uninstall),
                onClick = { onUninstall(extension) },
                icon = MaterialSymbols.Rounded.Delete,
            )
        }
    }
}

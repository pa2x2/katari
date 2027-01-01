package eu.kanade.presentation.browse.components

import androidx.compose.runtime.Composable
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.OpenInNew
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.button.IconButtonStyle
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Brings back the system's install prompt that an extension's install waits on ([InstallStep.AwaitingConfirmation]),
 * which the user may have left unanswered. Tonal, so it stands out as what the install needs and keeps its colour in a
 * row dimmed while it installs.
 */
@Composable
internal fun InstallPromptButton(onClick: () -> Unit) {
    IconButton(
        icon = MaterialSymbols.AutoMirroredRounded.OpenInNew,
        contentDescription = stringResource(MR.strings.ext_show_install_prompt),
        onClick = onClick,
        style = IconButtonStyle.Tonal,
    )
}

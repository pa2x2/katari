package eu.kanade.presentation.entry.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.AccountCircle
import app.katari.icons.materialsymbols.rounded.Download
import app.katari.icons.materialsymbols.rounded.Info
import app.katari.icons.materialsymbols.rounded.OpenInBrowser
import app.katari.icons.materialsymbols.rounded.Refresh
import app.katari.icons.materialsymbols.rounded.RestartAlt
import app.katari.icons.materialsymbols.rounded.Settings
import app.katari.icons.materialsymbols.rounded.VerifiedUser
import app.katari.icons.materialsymbols.roundedfilled.PlayArrow
import app.katari.presentation.kit.button.FloatingActionButton
import app.katari.presentation.kit.focus.firstKeyLandsHere
import eu.kanade.tachiyomi.ui.entry.mainaction.EntryMainAction
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The floating main button of an entry's page, gone while [action] is null. [openLabel] names what opening the entry
 * does there, for [EntryMainAction.Start], [EntryMainAction.Resume] and [EntryMainAction.Again]. [resumeProgress] is how
 * far through the chapter Resume opens is, null where that isn't known.
 */
@Composable
fun EntryMainActionButton(
    action: EntryMainAction?,
    onClick: (EntryMainAction) -> Unit,
    openLabel: @Composable (EntryMainAction) -> String,
    resumeProgress: Float?,
    expanded: Boolean,
    loading: Boolean,
) {
    // The button keeps its last label and icon while it animates out
    val last = remember { arrayOf(action ?: EntryMainAction.Start) }
    if (action != null) last[0] = action
    val shown = last[0]
    FloatingActionButton(
        label = when (shown) {
            EntryMainAction.Start, EntryMainAction.Resume, EntryMainAction.Again -> openLabel(shown)
            EntryMainAction.SignIn -> stringResource(MR.strings.action_sign_in)
            EntryMainAction.SourceSettings -> stringResource(MR.strings.source_settings)
            EntryMainAction.Retry -> stringResource(MR.strings.action_retry)
            EntryMainAction.InstallExtension -> stringResource(MR.strings.action_install_extension)
            EntryMainAction.TrustExtension -> stringResource(MR.strings.action_trust_extension)
            EntryMainAction.ExplainNotLoaded -> stringResource(MR.strings.ext_not_loaded_details)
            EntryMainAction.OpenInWebView -> stringResource(MR.strings.action_open_in_web_view)
        },
        icon = shown.icon,
        onClick = { onClick(shown) },
        modifier = if (action != null) Modifier.firstKeyLandsHere() else Modifier,
        expanded = expanded,
        visible = action != null,
        loading = loading,
        progress = resumeProgress.takeIf { shown == EntryMainAction.Resume },
    )
}

private val EntryMainAction.icon: ImageVector
    get() = when (this) {
        EntryMainAction.Start, EntryMainAction.Resume -> MaterialSymbols.RoundedFilled.PlayArrow
        EntryMainAction.Again -> MaterialSymbols.Rounded.RestartAlt
        EntryMainAction.SignIn -> MaterialSymbols.Rounded.AccountCircle
        EntryMainAction.SourceSettings -> MaterialSymbols.Rounded.Settings
        EntryMainAction.Retry -> MaterialSymbols.Rounded.Refresh
        EntryMainAction.InstallExtension -> MaterialSymbols.Rounded.Download
        EntryMainAction.TrustExtension -> MaterialSymbols.Rounded.VerifiedUser
        EntryMainAction.ExplainNotLoaded -> MaterialSymbols.Rounded.Info
        EntryMainAction.OpenInWebView -> MaterialSymbols.Rounded.OpenInBrowser
    }

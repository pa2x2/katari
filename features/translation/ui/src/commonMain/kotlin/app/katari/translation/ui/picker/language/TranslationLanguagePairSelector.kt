package app.katari.translation.ui.picker.language

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.ArrowDropDown
import app.katari.icons.materialsymbols.rounded.SwapHoriz
import app.katari.presentation.kit.button.ContentButton
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.surface.GroupCard
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * A rounded bar naming the source and target languages, each opening its picker, with a swap button between.
 * [sourceDetected] says under the source that the engine found it.
 */
@Composable
fun TranslationLanguagePairSelector(
    source: String,
    sourceDetected: Boolean,
    target: String,
    canSwap: Boolean,
    onChooseSource: () -> Unit,
    onChooseTarget: () -> Unit,
    onSwap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GroupCard(modifier = modifier.fillMaxWidth(), container = SurfaceContainer.High) {
        Row(
            modifier = Modifier.padding(horizontal = KatariTheme.spacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LanguageButton(
                value = source,
                onClick = onChooseSource,
                modifier = Modifier.weight(1f),
                note = if (sourceDetected) stringResource(MR.strings.translator_language_detected) else null,
            )
            IconButton(
                icon = MaterialSymbols.Rounded.SwapHoriz,
                contentDescription = stringResource(MR.strings.translation_settings_swap_languages),
                onClick = onSwap,
                enabled = canSwap,
            )
            LanguageButton(value = target, onClick = onChooseTarget, modifier = Modifier.weight(1f))
        }
    }
}

// A text button with a trailing drop-down arrow, whose label shortens rather than pushing the arrow out.
@Composable
private fun LanguageButton(
    value: String,
    onClick: () -> Unit,
    modifier: Modifier,
    note: String? = null,
) {
    ContentButton(onClick = onClick, modifier = modifier) {
        Row(
            modifier = Modifier
                .heightIn(min = KatariTheme.sizes.touchTarget)
                .padding(horizontal = KatariTheme.spacing.m),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f, fill = false),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = value,
                    role = TextRole.Label,
                    tone = ContentTone.Primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (note != null) {
                    Text(
                        text = note,
                        role = TextRole.Supporting,
                        tone = ContentTone.Secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Icon(MaterialSymbols.Rounded.ArrowDropDown, contentDescription = null, tone = ContentTone.Primary)
        }
    }
}

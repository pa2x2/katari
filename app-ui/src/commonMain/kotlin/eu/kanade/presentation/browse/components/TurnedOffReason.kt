package eu.kanade.presentation.browse.components

import androidx.compose.runtime.Composable
import eu.kanade.domain.source.interactor.TurnedOffSource
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** What turned the source off. */
@Composable
internal fun TurnedOffSource.reason(): String = stringResource(
    if (sourceOff) MR.strings.source_turned_off else MR.strings.source_language_turned_off,
)

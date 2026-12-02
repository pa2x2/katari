package eu.kanade.presentation.more

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.mascot.Pon
import app.katari.presentation.kit.mascot.PonCut
import app.katari.presentation.kit.mascot.PonPose
import app.katari.presentation.kit.progress.LoadingIndicator
import app.katari.presentation.kit.surface.Surface
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Shown instead of the app while migrations from the previous version run, so a slow first launch
 * after an update doesn't look like the app hanging: Pon reads while it waits.
 */
@Composable
fun AppMigratingScreen() {
    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .safeDrawingPadding()
                .padding(horizontal = KatariTheme.spacing.xxl),
            verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.l, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Pon(PonPose.Read, PonCut.Bust)
            Text(
                text = stringResource(MR.strings.app_migrating_title),
                role = TextRole.ScreenTitle,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(MR.strings.app_migrating_summary),
                role = TextRole.Body,
                tone = ContentTone.Secondary,
                textAlign = TextAlign.Center,
            )
            // Pon keeps still when motion is reduced, so the page still needs something that shows it's working
            LoadingIndicator(modifier = Modifier.size(KatariTheme.sizes.icon))
        }
    }
}

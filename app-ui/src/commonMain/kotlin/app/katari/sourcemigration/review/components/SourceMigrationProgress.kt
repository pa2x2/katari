package app.katari.sourcemigration.review.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.progress.WavyProgressIndicator
import app.katari.presentation.kit.surface.GroupCard
import app.katari.presentation.kit.surface.StatusPill
import app.katari.presentation.kit.surface.StatusTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** How far the background search for replacements has got, and whether it runs or is paused. */
@Composable
internal fun SourceMigrationDiscoveryProgress(
    completed: Int,
    total: Int,
    paused: Boolean,
    waitingForNetwork: Boolean,
    modifier: Modifier = Modifier,
) {
    GroupCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = KatariTheme.spacing.m, vertical = KatariTheme.spacing.s),
    ) {
        Column(
            modifier = Modifier.padding(KatariTheme.spacing.l),
            verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(MR.strings.sourceMigration_findingReplacements),
                        role = TextRole.SectionTitle,
                    )
                    Text(
                        text = stringResource(MR.strings.sourceMigration_discoveryProgress, completed, total),
                        role = TextRole.Supporting,
                    )
                }
                if (paused) {
                    StatusPill(
                        text = stringResource(MR.strings.sourceMigration_discoveryPaused),
                        tone = StatusTone.ActionRequired,
                    )
                } else {
                    StatusPill(
                        text = stringResource(
                            if (waitingForNetwork) {
                                MR.strings.waiting_for_network
                            } else {
                                MR.strings.sourceMigrationReview_running
                            },
                        ),
                        tone = StatusTone.Checking,
                    )
                }
            }
            WavyProgressIndicator(
                progress = { fraction(completed, total) },
                modifier = Modifier.fillMaxWidth(),
                running = !paused,
                onContainer = true,
            )
            Text(
                text = stringResource(MR.strings.sourceMigrationReview_discoveryBackground),
                role = TextRole.Supporting,
            )
        }
    }
}

/** How many of the included entries have been migrated so far. */
@Composable
internal fun SourceMigrationExecutionProgress(completed: Int, total: Int) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = KatariTheme.spacing.m),
        verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
    ) {
        Text(
            text = stringResource(MR.strings.sourceMigrationReview_migrationProgress, completed, total),
            role = TextRole.SectionTitle,
        )
        WavyProgressIndicator(
            progress = { fraction(completed, total) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private fun fraction(completed: Int, total: Int): Float = if (total == 0) 0f else completed.toFloat() / total

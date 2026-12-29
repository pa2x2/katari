package eu.kanade.presentation.more.stats.recap.components.time

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.content.chartCell
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.presentation.more.stats.recap.components.LocalRecapPalette
import eu.kanade.presentation.more.stats.recap.motion.RecapGrow
import eu.kanade.presentation.more.stats.recap.motion.rememberRecapEntrance

/** A bar for each month, growing in together, the [highlight] one in full accent and the rest dimmed. */
@Composable
internal fun RecapMonthBars(
    values: List<Long>,
    labels: List<String>,
    highlight: Int,
    height: Dp,
    modifier: Modifier = Modifier,
) {
    val palette = LocalRecapPalette.current
    val grow by rememberRecapEntrance(GROW_MILLIS, GROW_DELAY_MILLIS, RecapGrow)
    val max = values.maxOrNull()?.coerceAtLeast(1L) ?: 1L
    Row(
        horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs),
        modifier = modifier.fillMaxWidth().height(height),
    ) {
        values.forEachIndexed { index, value ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs, Alignment.Bottom),
                modifier = Modifier.weight(1f).fillMaxHeight(),
            ) {
                Box(
                    contentAlignment = Alignment.BottomCenter,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                ) {
                    if (value > 0L) {
                        val share = maxOf(MIN_SHARE, value.toFloat() / max) * grow
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(share.coerceIn(0.001f, 1f))
                                .chartCell()
                                .background(if (index == highlight) palette.accent else palette.accentMuted),
                        )
                    }
                }
                Text(
                    text = labels[index],
                    role = TextRole.Badge,
                    tone = ContentTone.Secondary,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            }
        }
    }
}

/** The least a bar shows, so a little time still reads as some; no time shows no bar. */
private const val MIN_SHARE = 0.03f
private const val GROW_MILLIS = 1_100
private const val GROW_DELAY_MILLIS = 150

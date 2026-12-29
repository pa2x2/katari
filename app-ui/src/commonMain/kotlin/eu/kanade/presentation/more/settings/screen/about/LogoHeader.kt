package eu.kanade.presentation.more.settings.screen.about

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.mascot.PonOnRows
import app.katari.presentation.kit.mascot.PonPose
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.ui.resources.Res
import app.katari.ui.resources.ic_katari
import app.katari.ui.resources.ic_moon
import org.jetbrains.compose.resources.painterResource

/**
 * The app logo heading About, with Pon standing on the row group that follows. A [nightly] has the moon of its launcher
 * icon around the logo, and Pon asleep.
 */
@Composable
internal fun LogoHeader(nightly: Boolean) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .padding(top = KatariTheme.spacing.xxl + KatariTheme.spacing.xl, bottom = KatariTheme.spacing.m)
                .size(KatariTheme.sizes.artworkLarge),
        ) {
            if (nightly) {
                Icon(
                    painter = painterResource(Res.drawable.ic_moon),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    tone = ContentTone.Primary,
                )
            }
            Icon(
                painter = painterResource(Res.drawable.ic_katari),
                contentDescription = null,
                modifier = if (nightly) Modifier.align(InsideMoon).fillMaxSize(INSIDE_MOON) else Modifier.fillMaxSize(),
            )
        }
        PonOnRows(if (nightly) PonPose.Asleep else PonPose.Hello)
    }
}

// The open part of the crescent, up and to the right of its middle
private val InsideMoon = BiasAlignment(horizontalBias = 0.34f, verticalBias = -0.3f)
private const val INSIDE_MOON = 0.58f

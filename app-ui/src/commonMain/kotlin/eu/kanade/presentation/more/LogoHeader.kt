package eu.kanade.presentation.more

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.mascot.PonOnRows
import app.katari.presentation.kit.mascot.PonPose
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.ui.resources.Res
import app.katari.ui.resources.ic_katari
import org.jetbrains.compose.resources.painterResource

/** The app logo heading a screen, with [below] under it and Pon standing on the row group that follows. */
@Composable
fun LogoHeader(
    iconPadding: PaddingValues = PaddingValues(),
    below: @Composable () -> Unit = {},
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painter = painterResource(Res.drawable.ic_katari),
            contentDescription = null,
            modifier = Modifier
                .padding(iconPadding)
                .size(KatariTheme.sizes.artworkLarge),
        )
        below()
        PonOnRows(PonPose.Hello)
    }
}

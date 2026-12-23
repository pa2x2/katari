package app.katari.presentation.kit.gesture

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import app.katari.presentation.kit.content.LegendSwatch
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.control.ChoicePage
import app.katari.presentation.kit.list.LocalRowDensity
import app.katari.presentation.kit.list.rowGroupTextInset
import app.katari.presentation.kit.list.verticalPadding
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import tachiyomi.presentation.core.i18n.stringResource

/**
 * A reader's tap [zones] drawn on a small page in the colours [TapZoneOverlay] tints them with, picturing a tap-zone
 * layout among the others in its setting. The page outside every zone opens the menu, as a tap there does.
 */
@Composable
fun TapZonePicture(zones: List<TapZone>, modifier: Modifier = Modifier) {
    ChoicePage(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(TapZoneRole.Menu.pictureColor)
            zones.forEach { zone ->
                drawRect(
                    color = zone.role.pictureColor,
                    topLeft = Offset(size.width * zone.left, size.height * zone.top),
                    size = Size(size.width * (zone.right - zone.left), size.height * (zone.bottom - zone.top)),
                )
            }
        }
    }
}

/**
 * What the colours of [TapZonePicture]s stand for, for the [roles] they show, such as under a reader's tap-zone
 * layouts.
 */
@Composable
fun TapZoneLegend(roles: List<TapZoneRole>, modifier: Modifier = Modifier) {
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = rowGroupTextInset(),
                end = rowGroupTextInset(),
                bottom = LocalRowDensity.current.verticalPadding,
            ),
        horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m),
        verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs),
    ) {
        roles.forEach { role ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LegendSwatch(role.pictureColor)
                Text(stringResource(role.label), role = TextRole.Supporting)
            }
        }
    }
}

// Toned down, as zones this small in the full colours would stand out from everything around them
private val TapZoneRole.pictureColor: Color
    get() = color.copy(alpha = PICTURE_ALPHA).compositeOver(Color.Black)

private const val PICTURE_ALPHA = .8f

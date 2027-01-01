package app.katari.presentation.kit.gesture

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import app.katari.presentation.kit.layout.BoxWithConstraints
import app.katari.presentation.kit.theme.TextRole
import app.katari.presentation.kit.theme.style
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** What tapping a zone does, which picks its colour and label. */
enum class TapZoneRole { Menu, Previous, Next, Left, Right }

/** A tap zone as fractions of the area it covers, from its top-left corner. */
@Immutable
data class TapZone(val left: Float, val top: Float, val right: Float, val bottom: Float, val role: TapZoneRole)

/**
 * Shows where the tap [zones] of a reader are: each zone tinted by its role and labelled with it, fading in when
 * [visible] turns true and out when it turns false. It takes no input, so the reader below keeps every touch.
 */
@Composable
fun TapZoneOverlay(zones: List<TapZone>, visible: Boolean, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = visible && zones.isNotEmpty(),
        modifier = modifier,
        enter = fadeIn(tween(FADE_MILLIS)),
        exit = fadeOut(tween(FADE_MILLIS)),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = AbsoluteAlignment.TopLeft) {
            zones.forEach { zone ->
                Box(
                    modifier = Modifier
                        .absoluteOffset(maxWidth * zone.left, maxHeight * zone.top)
                        .size(maxWidth * (zone.right - zone.left), maxHeight * (zone.bottom - zone.top))
                        .background(zone.role.color.copy(alpha = OVERLAY_ALPHA)),
                    contentAlignment = Alignment.Center,
                ) {
                    ZoneLabel(stringResource(zone.role.label))
                }
            }
        }
    }
}

// Light text with a dark outline reads on every zone colour and on any page showing through
@Composable
private fun ZoneLabel(text: String) {
    val style = TextRole.DetailTitle.style(MaterialTheme.typography)
    Box(contentAlignment = Alignment.Center) {
        Text(
            text = text,
            color = Color.Black,
            textAlign = TextAlign.Center,
            style = style.copy(drawStyle = Stroke(width = OUTLINE_WIDTH)),
        )
        Text(text = text, color = Color.White, textAlign = TextAlign.Center, style = style)
    }
}

internal val TapZoneRole.color: Color
    get() = when (this) {
        TapZoneRole.Menu -> Color(0xFF95818D)
        TapZoneRole.Previous -> Color(0xFFFF7733)
        TapZoneRole.Next -> Color(0xFF84E296)
        TapZoneRole.Left -> Color(0xFF7D1128)
        TapZoneRole.Right -> Color(0xFFA6CFD5)
    }

internal val TapZoneRole.label
    get() = when (this) {
        TapZoneRole.Menu -> MR.strings.action_menu
        TapZoneRole.Previous -> MR.strings.nav_zone_prev
        TapZoneRole.Next -> MR.strings.nav_zone_next
        TapZoneRole.Left -> MR.strings.nav_zone_left
        TapZoneRole.Right -> MR.strings.nav_zone_right
    }

// Light enough that the page still shows through
private const val OVERLAY_ALPHA = .33f

private const val FADE_MILLIS = 1000
private const val OUTLINE_WIDTH = 8f

package tachiyomi.presentation.widget.components

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.Text
import androidx.glance.unit.ColorProvider
import app.katari.presentation.kit.widget.WidgetMetrics
import app.katari.presentation.kit.widget.widgetNoteStyle
import tachiyomi.core.common.Constants
import tachiyomi.i18n.*
import tachiyomi.i18n.context.stringResource
import tachiyomi.presentation.widget.R

@Composable
fun LockedWidget(
    foreground: ColorProvider,
    modifier: GlanceModifier = GlanceModifier,
) {
    val context = LocalContext.current
    val intent = Intent(context, Class.forName(Constants.MAIN_ACTIVITY)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    Box(
        modifier = modifier
            .clickable(actionStartActivity(intent))
            .padding(WidgetMetrics.messageInset),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                provider = ImageProvider(R.drawable.pon_icon_pon_40),
                contentDescription = null,
                modifier = GlanceModifier.size(WidgetMetrics.lockedPonSize.width, WidgetMetrics.lockedPonSize.height),
            )
            Spacer(GlanceModifier.height(WidgetMetrics.mascotGap))
            Text(
                text = context.stringResource(MR.strings.appwidget_unavailable_locked),
                style = widgetNoteStyle(foreground),
            )
        }
    }
}

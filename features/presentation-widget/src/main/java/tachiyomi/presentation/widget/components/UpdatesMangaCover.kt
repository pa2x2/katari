package tachiyomi.presentation.widget.components

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.ContentScale
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.size
import androidx.glance.text.Text
import androidx.glance.unit.ColorProvider
import app.katari.presentation.kit.content.firstLetter
import app.katari.presentation.kit.widget.widgetTitleCoverStyle
import tachiyomi.presentation.widget.R
import tachiyomi.presentation.widget.WidgetMetrics
import tachiyomi.presentation.widget.util.appWidgetInnerRadius

/** An entry's cover, or its [title]'s first letter in [contentColor] when it has none. */
@Composable
fun UpdatesEntryCover(
    cover: Bitmap?,
    title: String,
    contentColor: ColorProvider,
    modifier: GlanceModifier = GlanceModifier,
) {
    Box(
        modifier = modifier
            .size(width = WidgetMetrics.coverWidth, height = WidgetMetrics.coverHeight)
            .appWidgetInnerRadius(),
    ) {
        if (cover != null) {
            Image(
                provider = ImageProvider(cover),
                contentDescription = null,
                modifier = GlanceModifier
                    .fillMaxSize()
                    .appWidgetInnerRadius(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(ImageProvider(R.drawable.appwidget_title_cover)),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = firstLetter(title), style = widgetTitleCoverStyle(contentColor), maxLines = 1)
            }
        }
    }
}

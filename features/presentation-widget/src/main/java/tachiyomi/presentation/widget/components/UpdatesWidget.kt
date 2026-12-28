package tachiyomi.presentation.widget.components

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.CircularProgressIndicator
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.Text
import androidx.glance.unit.ColorProvider
import app.katari.presentation.kit.widget.widgetMessageStyle
import tachiyomi.core.common.Constants
import tachiyomi.i18n.*
import tachiyomi.i18n.context.stringResource
import tachiyomi.presentation.widget.R
import tachiyomi.presentation.widget.UpdatedEntry
import tachiyomi.presentation.widget.WidgetMetrics
import tachiyomi.presentation.widget.util.calculateRowAndColumnCount

@Composable
fun UpdatesWidget(
    data: List<UpdatedEntry>?,
    contentColor: ColorProvider,
    topPadding: Dp,
    bottomPadding: Dp,
    modifier: GlanceModifier = GlanceModifier,
) {
    val context = LocalContext.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier,
    ) {
        if (data == null) {
            CircularProgressIndicator(color = contentColor)
        } else if (data.isEmpty()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Image(
                    provider = ImageProvider(R.drawable.pon_head_asleep),
                    contentDescription = null,
                    modifier = GlanceModifier.size(
                        WidgetMetrics.asleepHeadSize.width,
                        WidgetMetrics.asleepHeadSize.height,
                    ),
                )
                Spacer(GlanceModifier.height(WidgetMetrics.mascotGap))
                Text(
                    text = context.stringResource(MR.strings.information_no_recent),
                    style = widgetMessageStyle(contentColor),
                )
            }
        } else {
            val (rowCount, columnCount) = LocalSize.current.calculateRowAndColumnCount(topPadding, bottomPadding)
            Column(
                modifier = GlanceModifier.fillMaxHeight(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                (0..<rowCount).forEach { i ->
                    val coverRow = (0..<columnCount).mapNotNull { j ->
                        data.getOrNull(j + (i * columnCount))
                    }
                    if (coverRow.isNotEmpty()) {
                        Row(
                            modifier = GlanceModifier
                                .padding(vertical = WidgetMetrics.rowGap)
                                .fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            coverRow.forEach { entry ->
                                Box(
                                    modifier = GlanceModifier
                                        .padding(horizontal = WidgetMetrics.coverGap),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    val intent = Intent(
                                        context,
                                        Class.forName(Constants.MAIN_ACTIVITY),
                                    ).apply {
                                        action = Constants.SHORTCUT_MANGA
                                        putExtra(Constants.ENTRY_EXTRA, entry.id)
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)

                                        // https://issuetracker.google.com/issues/238793260
                                        addCategory(entry.id.toString())
                                    }
                                    UpdatesEntryCover(
                                        cover = entry.cover,
                                        title = entry.title,
                                        contentColor = contentColor,
                                        modifier = GlanceModifier.clickable(actionStartActivity(intent)),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

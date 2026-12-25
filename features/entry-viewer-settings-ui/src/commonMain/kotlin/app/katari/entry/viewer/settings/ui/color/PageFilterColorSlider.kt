package app.katari.entry.viewer.settings.ui.color

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.list.SliderRow
import dev.icerock.moko.resources.StringResource
import tachiyomi.core.common.preference.Preference
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.roundToInt

/** What is mixed into a page colour filter: its three colours, and how strongly it covers the page. */
enum class PageFilterChannel(val title: StringResource, private val bitShift: Int, internal val levels: IntRange) {
    Red(MR.strings.color_filter_r_value, bitShift = 16, levels = 0..CHANNEL_MAX),
    Green(MR.strings.color_filter_g_value, bitShift = 8, levels = 0..CHANNEL_MAX),
    Blue(MR.strings.color_filter_b_value, bitShift = 0, levels = 0..CHANNEL_MAX),

    /** The filter's alpha, in percent. */
    Strength(MR.strings.color_filter_strength, bitShift = 24, levels = 0..100),
    ;

    internal fun levelOf(argb: Int): Int =
        (((argb ushr bitShift) and CHANNEL_MAX) * levels.last / CHANNEL_MAX.toFloat()).roundToInt()

    internal fun mixedInto(argb: Int, level: Int): Int {
        val value = (level * CHANNEL_MAX / levels.last.toFloat()).roundToInt()
        return (value shl bitShift) or (argb and (CHANNEL_MAX shl bitShift).inv())
    }
}

/**
 * The slider that sets [channel] of a page colour filter, whose colour is [argb], in a viewer's settings and on the
 * viewer's page in Settings. The four channels are one [setting], so each shows its marks.
 */
@Composable
fun PageFilterColorSlider(
    channel: PageFilterChannel,
    argb: Int,
    onChange: (Int) -> Unit,
    setting: Preference<Int>,
    modifier: Modifier = Modifier,
) {
    val level = channel.levelOf(argb)
    SliderRow(
        title = stringResource(channel.title),
        value = level,
        valueRange = channel.levels,
        steps = 0,
        valueText = if (channel == PageFilterChannel.Strength) {
            stringResource(MR.strings.percent, level)
        } else {
            level.toString()
        },
        onValueChange = { onChange(channel.mixedInto(argb, it)) },
        modifier = modifier,
        setting = setting,
    )
}

private const val CHANNEL_MAX = 0xFF

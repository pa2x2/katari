package app.katari.entry.viewer.chrome.ui.position

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.roundToInt

enum class ReaderPageNavigatorType {
    HORIZONTAL_LTR,
    HORIZONTAL_RTL,
    VERTICAL_LEFT,
    VERTICAL_RIGHT,
    ;

    fun isHorizontal() = this == HORIZONTAL_LTR || this == HORIZONTAL_RTL
}

/**
 * Whether a horizontal navigator starts at its right end: as the pages it stands for turn, [pagesRightToLeft] or not,
 * or as the app's language runs where that is null, for what is read downwards and has no start on either side.
 */
@Composable
fun navigatorRunsRightToLeft(pagesRightToLeft: Boolean?): Boolean =
    pagesRightToLeft ?: (LocalLayoutDirection.current == LayoutDirection.Rtl)

@Composable
fun ReaderPageNavigator(
    type: ReaderPageNavigatorType,
    onNextSection: (() -> Unit)?,
    nextSectionEnabled: Boolean,
    onPreviousSection: (() -> Unit)?,
    previousSectionEnabled: Boolean,
    currentPage: Int,
    totalPages: Int,
    onPageIndexChange: (Int) -> Unit,
    onPageIndexChangeFinished: ((Int) -> Unit)? = null,
    showSinglePageLabel: Boolean = false,
    previousSectionDescription: String,
    nextSectionDescription: String,
    modifier: Modifier = Modifier,
) {
    val total = totalPages.coerceAtLeast(1)
    ReaderPositionNavigator(
        type = type,
        onNextSection = onNextSection,
        nextSectionEnabled = nextSectionEnabled,
        onPreviousSection = onPreviousSection,
        previousSectionEnabled = previousSectionEnabled,
        value = currentPage.coerceIn(1, total).toFloat(),
        valueRange = 1f..total.toFloat(),
        steps = (total - 2).coerceAtLeast(0),
        formatValue = { it.roundToInt().toString() },
        endLabel = total.toString(),
        contentDescription = stringResource(MR.strings.page),
        describeValue = { stringResource(MR.strings.position_of_count, it.roundToInt(), total) },
        onValueChange = { onPageIndexChange(it.roundToInt() - 1) },
        onValueChangeFinished = { onPageIndexChangeFinished?.invoke(it.roundToInt() - 1) },
        previousSectionDescription = previousSectionDescription,
        nextSectionDescription = nextSectionDescription,
        modifier = modifier,
        showSinglePageLabel = showSinglePageLabel,
    )
}

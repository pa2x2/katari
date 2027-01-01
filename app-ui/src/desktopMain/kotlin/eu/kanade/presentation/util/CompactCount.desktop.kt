package eu.kanade.presentation.util

import com.ibm.icu.text.CompactDecimalFormat
import tachiyomi.i18n.locale.formatLocale

internal actual fun compactCount(count: Long): String =
    CompactDecimalFormat.getInstance(formatLocale(), CompactDecimalFormat.CompactStyle.SHORT).format(count)

package eu.kanade.presentation.util

import android.icu.text.CompactDecimalFormat
import java.util.Locale

internal actual fun compactCount(count: Long): String =
    CompactDecimalFormat.getInstance(Locale.getDefault(), CompactDecimalFormat.CompactStyle.SHORT).format(count)

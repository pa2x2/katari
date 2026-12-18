package eu.kanade.tachiyomi.ui.reader.viewer.strip

import androidx.compose.ui.unit.IntSize

/**
 * The sizes the long strip shows its pages at, by slot key, known once a page opens ahead or shows, so a page composed
 * after that takes its height at once instead of a placeholder's while its image opens. A size holds only under the
 * image settings it was opened with, since those can change it, as cropping borders does.
 */
internal class StripPageSizes {
    private val sizes = mutableMapOf<String, ShownSize>()

    operator fun get(slotKey: String, settingsKey: Any): IntSize? =
        sizes[slotKey]?.takeIf { it.settingsKey == settingsKey }?.size

    operator fun set(slotKey: String, settingsKey: Any, size: IntSize) {
        sizes[slotKey] = ShownSize(settingsKey, size)
    }
}

private class ShownSize(val settingsKey: Any, val size: IntSize)

package app.katari.entry.interactions.reader.settings

import androidx.compose.ui.graphics.BlendMode
import app.katari.entry.interactions.reader.tools.MangaReaderTool
import app.katari.entry.viewer.settings.ViewerSettingBinder
import app.katari.entry.viewer.settings.ViewerSettingDefinition
import app.katari.entry.viewer.settings.ViewerSettingsProvider
import app.katari.entry.viewer.settings.shared.ReaderCapabilityId
import app.katari.entry.viewer.settings.shared.ReaderSharedSettingId
import app.katari.entry.viewer.settings.shared.StandardReaderCapabilities
import app.katari.entry.viewer.settings.shared.StandardReaderSharedSettingIds
import app.katari.entry.viewer.settings.tools.ViewerToolLayout
import dev.icerock.moko.resources.StringResource
import tachiyomi.core.common.preference.Preference
import tachiyomi.i18n.*

/**
 * Manga reader viewer settings contract.
 *
 * Every setting is declared once here as a [ViewerSettingDefinition]; the in-reader dialog, the app settings screen,
 * and reader runtime all resolve values through `ViewerSettingBinder` so per-entry overrides behave consistently.
 */
interface MangaReaderSettings : ViewerSettingsProvider {
    val reading: MangaReaderReadingDefinitions
    val display: MangaReaderDisplayDefinitions
    val pager: MangaReaderPagerDefinitions
    val webtoon: MangaReaderWebtoonDefinitions
    val navigation: MangaReaderNavigationDefinitions
    val colorFilter: MangaReaderColorFilterDefinitions
    val pageText: MangaReaderPageTextDefinitions

    override val settings: List<ViewerSettingDefinition<*>>
        get() = reading.all +
            display.all +
            pager.all +
            webtoon.all +
            navigation.all +
            colorFilter.all +
            pageText.all

    override val sharedSettingDefinitions: Map<ReaderSharedSettingId, ViewerSettingDefinition<Boolean>>
        get() = mapOf(
            StandardReaderSharedSettingIds.NextChapterPreparation to reading.prepareNextChapter,
            StandardReaderSharedSettingIds.EInkScreen to display.eInkScreen,
        )

    override suspend fun turnsRightToLeft(entryId: Long, binder: ViewerSettingBinder): Boolean =
        binder.resolve(reading.readingMode, entryId).effectiveValue == ReadingMode.RIGHT_TO_LEFT.flagValue

    /** Where the reader shows each of its tools, for every series and reading mode. */
    val toolLayout: Preference<ViewerToolLayout<MangaReaderTool>>

    enum class TappingInvertMode(
        val titleRes: StringResource,
        val shouldInvertHorizontal: Boolean = false,
        val shouldInvertVertical: Boolean = false,
    ) {
        NONE(MR.strings.tapping_inverted_none),
        HORIZONTAL(MR.strings.tapping_inverted_horizontal, shouldInvertHorizontal = true),
        VERTICAL(MR.strings.tapping_inverted_vertical, shouldInvertVertical = true),
        BOTH(MR.strings.tapping_inverted_both, shouldInvertHorizontal = true, shouldInvertVertical = true),
    }

    enum class ReaderHideThreshold(val threshold: Int) {
        HIGHEST(5),
        HIGH(13),
        LOW(31),
        LOWEST(47),
    }

    companion object {
        const val PROVIDER_ID = "builtin.manga.reader"
        const val READING_MODE_KEY = "reading_mode"
        const val ORIENTATION_KEY = "orientation"

        /** Reader capabilities the manga reader session provides to shared settings. */
        val READER_CAPABILITIES: Set<ReaderCapabilityId> = setOf(
            StandardReaderCapabilities.NextChapterPreparation,
            StandardReaderCapabilities.EInkRefresh,
        )

        /** Keys used by app-level profile migrations that predate the settings provider. */
        const val CHAPTER_TRANSITION_PREFERENCE_KEY = "chapter_transition"
        const val VERTICAL_NAVIGATOR_PREFERENCE_KEY = "pref_vertical_navigator"
        const val VERTICAL_NAVIGATOR_ON_LEFT_PREFERENCE_KEY = "pref_vertical_navigator_on_left"
        const val SHOW_STATUS_BAR_PREFERENCE_KEY = "pref_reader_show_status_bar"
        const val SHOW_NAVIGATION_BAR_PREFERENCE_KEY = "pref_reader_show_navigation_bar"
        const val PAGE_TURN_PREFERENCE_KEY = "pref_page_turn"

        const val AUTO_SCROLL_LEVEL_MIN = 0
        const val AUTO_SCROLL_LEVEL_MAX = 6
        const val AUTO_SCROLL_LEVEL_DEFAULT = 3

        const val WEBTOON_PADDING_MIN = 0
        const val WEBTOON_PADDING_MAX = 25

        val AUTO_SCROLL_SPEED_RANGE = AUTO_SCROLL_LEVEL_MIN..AUTO_SCROLL_LEVEL_MAX

        val AutoScrollLevelLabels = listOf(
            MR.strings.auto_scroll_speed_slowest,
            MR.strings.auto_scroll_speed_slower,
            MR.strings.auto_scroll_speed_slow,
            MR.strings.double_tap_anim_speed_normal,
            MR.strings.double_tap_anim_speed_fast,
            MR.strings.auto_scroll_speed_faster,
            MR.strings.auto_scroll_speed_fastest,
        )

        val TapZones = listOf(
            MR.strings.automatic_nav,
            MR.strings.l_nav,
            MR.strings.kindlish_nav,
            MR.strings.edge_nav,
            MR.strings.right_and_left_nav,
            MR.strings.disabled_nav,
        )

        /** The label of each choice, by the value the setting keeps. */
        val ImageScaleType = mapOf(
            1 to MR.strings.scale_type_fit_screen,
            2 to MR.strings.scale_type_stretch,
            3 to MR.strings.scale_type_fit_width,
            4 to MR.strings.scale_type_fit_height,
            5 to MR.strings.scale_type_original_size,
            6 to MR.strings.scale_type_smart_fit,
        )

        /** The label of each choice, by the value the setting keeps. */
        val ZoomStart = mapOf(
            1 to MR.strings.zoom_start_automatic,
            2 to MR.strings.zoom_start_left,
            3 to MR.strings.zoom_start_right,
            4 to MR.strings.zoom_start_center,
        )

        val ColorFilterMode = listOf(
            MR.strings.filter_mode_normal to BlendMode.SrcOver,
            MR.strings.filter_mode_multiply to BlendMode.Modulate,
            MR.strings.filter_mode_screen to BlendMode.Screen,
            MR.strings.filter_mode_overlay to BlendMode.Overlay,
            MR.strings.filter_mode_lighten to BlendMode.Lighten,
            MR.strings.filter_mode_darken to BlendMode.Darken,
        )

        /** How the colour filter is laid over pages in mode [index] of [ColorFilterMode]. */
        fun colorFilterBlendMode(index: Int): BlendMode = ColorFilterMode.getOrNull(index)?.second ?: BlendMode.SrcOver
    }
}

package app.katari.sync.ui.arrival.change.named

import app.katari.enhancement.api.EnhancementCatalog
import app.katari.entry.interactions.media.EntryViewerSettingsFeature
import app.katari.entry.interactions.reader.settings.BookDocumentReaderSettings
import app.katari.entry.interactions.reader.settings.BookDocumentReaderTheme
import app.katari.entry.interactions.reader.settings.BookTextRule
import app.katari.entry.interactions.reader.settings.MangaReaderSettings
import app.katari.entry.interactions.reader.tools.BookReaderTool
import app.katari.entry.interactions.reader.tools.MangaReaderTool
import app.katari.platform.presentation.platformPresentation
import app.katari.profiles.core.ProfileStore
import app.katari.sync.ui.arrival.change.listChange
import app.katari.sync.ui.arrival.change.setChanges
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The readers' settings no Settings row stores, read through the definitions the readers this platform has give
 * Settings: the manga reader's brightness, long press, image enhancement and tools, the book reader's saved colours,
 * text rules and tools; and the colour the manga reader's filter mixes, whose rows are titled after its parts.
 */
internal fun readerNamedSettings(
    viewerSettings: EntryViewerSettingsFeature,
    profileStore: ProfileStore,
    enhancement: EnhancementCatalog,
): List<NamedSetting> {
    val surfaces = viewerSettings.destinations.map { it.settings }
    return surfaces.filterIsInstance<MangaReaderSettings>().firstOrNull()?.let {
        mangaReader(it, profileStore, enhancement)
    }.orEmpty() +
        surfaces.filterIsInstance<BookDocumentReaderSettings>().firstOrNull()?.let {
            bookReader(it, profileStore)
        }.orEmpty()
}

/**
 * The readers' synced settings this platform doesn't offer, by key: the manga reader's long press where nothing is long
 * pressed. Another device's change to one of them changes nothing here.
 */
internal fun readerSettingsNotOffered(
    viewerSettings: EntryViewerSettingsFeature,
    profileStore: ProfileStore,
): Set<String> {
    if (platformPresentation.pointer.pageActionsOnLongPressLabel != null) return emptySet()
    val manga = viewerSettings.destinations.map { it.settings }.filterIsInstance<MangaReaderSettings>().firstOrNull()
    return setOfNotNull(manga?.let { profileStore.preferenceKey(it.reading.readWithLongTap.profilePreference) })
}

private fun mangaReader(
    manga: MangaReaderSettings,
    profileStore: ProfileStore,
    enhancement: EnhancementCatalog,
): List<NamedSetting> {
    val colorFilter = manga.colorFilter
    return listOfNotNull(
        switchSetting(
            MR.strings.pref_custom_brightness,
            profileStore.booleanPreference(colorFilter.customBrightness.profilePreference),
        ).changedAt(MR.strings.sync_setting_place_manga_reader),
        valueSetting(
            MR.strings.pref_custom_brightness_level,
            profileStore.intPreference(colorFilter.customBrightnessValue.profilePreference),
        ) { it.toString() }.changedAt(MR.strings.sync_setting_place_manga_reader),
        valueSetting(
            MR.strings.color_filter_color,
            profileStore.intPreference(colorFilter.colorFilterValue.profilePreference),
        ) { argb -> "#" + argb.toUInt().toString(HEX).padStart(ARGB_DIGITS, '0').uppercase() },
        upscalingSetting(
            profileStore.stringPreference(manga.display.pictureEnhancement.preset.profilePreference),
            enhancement,
        ),
        toolLayoutSetting(
            MR.strings.pref_manga_reader,
            profileStore.objectPreference(
                manga.toolLayout,
                MangaReaderTool.catalogue::encode,
                MangaReaderTool.catalogue::decode,
            ),
            MangaReaderTool::title,
        ).changedAt(MR.strings.sync_setting_place_manga_reader),
        // A platform that can't long press offers no such setting, so it has no name for it either
        platformPresentation.pointer.pageActionsOnLongPressLabel?.let { label ->
            switchSetting(label, profileStore.booleanPreference(manga.reading.readWithLongTap.profilePreference))
                .changedAt(MR.strings.sync_setting_place_manga_reader)
        },
    )
}

private fun bookReader(book: BookDocumentReaderSettings, profileStore: ProfileStore): List<NamedSetting> = listOf(
    namedSetting(
        MR.strings.sync_setting_saved_colors,
        profileStore.objectPreference(
            book.savedColors,
            BookDocumentReaderTheme::encodeCustomList,
            BookDocumentReaderTheme::decodeCustomList,
        ),
    ) { name, value, _ ->
        // Saved colours are named by their place in the list, as the reader's theme choices name them
        setChanges(name, value.before.toSet(), value.after.toSet(), { colors ->
            val place = value.after.indexOf(colors).takeIf { it >= 0 } ?: value.before.indexOf(colors)
            stringResource(MR.strings.book_document_reader_theme_custom, place + 1)
        })
    }.changedAt(MR.strings.sync_setting_place_book_reader),
    namedSetting(
        MR.strings.pref_book_text_rules,
        profileStore.objectPreference(book.textRules, BookTextRule::encodeList, BookTextRule::decodeList),
    ) { name, value, _ ->
        val before = value.before.associateBy { it.id }
        val after = value.after.associateBy { it.id }
        listOfNotNull(
            listChange(name, MR.strings.sync_arrived_added, (after.keys - before.keys).map { after.getValue(it).find }),
            listChange(
                name,
                MR.strings.sync_arrived_removed,
                (before.keys - after.keys).map {
                    before.getValue(it).find
                },
            ),
            listChange(
                name,
                MR.strings.sync_arrived_edited,
                after.keys.filter { it in before && after[it] != before[it] }.map { after.getValue(it).find },
            ),
        )
    },
    toolLayoutSetting(
        MR.strings.book_reader,
        profileStore.objectPreference(
            book.toolLayout,
            BookReaderTool.catalogue::encode,
            BookReaderTool.catalogue::decode,
        ),
        BookReaderTool::title,
    ).changedAt(MR.strings.sync_setting_place_book_reader),
)

private const val HEX = 16
private const val ARGB_DIGITS = 8

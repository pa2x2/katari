package app.katari.sync.client.setting.scope

/**
 * Settings changed together from a menu, a page of their own or one Settings row, such as the library menu's filters,
 * which no Settings screen lists one by one. They sync or stay on the device as one
 * ([app.katari.sync.client.part.ChoiceSet.menusOff]), with the area their keys belong to.
 */
enum class MenuSettings {
    /** The library's sort, from the library menu's Sort tab. */
    LIBRARY_SORT,

    /** The library's filters, from the library menu's Filter tab. */
    LIBRARY_FILTERS,

    /** How a title's chapter list is filtered, sorted and shown, saved by "Set as default" in its chapter menu. */
    CHAPTER_LIST_DEFAULTS,

    /** The Updates feed's filters, from its filter sheet. */
    UPDATES_FILTERS,

    /** The source languages shown and the sources pinned or hidden, from Browse's source and extension filters. */
    SOURCES,

    /** The feeds saved in Browse, with their presets, from its Feeds tab. */
    SAVED_FEEDS,

    /** How subtitles look in series without a look of their own, from its page in the players' Settings. */
    DEFAULT_SUBTITLE_LOOK,

    /** Which tabs the home screen shows and where, and the one it starts on, from Appearance's navigation editor. */
    HOME_SCREEN_TABS,

    /** What a long press or a right-click on a title in Browse does first, with the sources that do otherwise. */
    LONG_PRESS_PRIORITY,

    /** What picking a title of one chapter opens, with the sources that do otherwise. */
    SINGLE_TITLES,

    /** The content warnings of the extensions offered, whose "Not rated" is stored apart from the others. */
    CONTENT_WARNINGS,

    /** The sources searched when migrating a title and how, from the migration screens. */
    MIGRATION_OPTIONS,

    /** The categories Upcoming shows or leaves out, from its filter sheet. */
    UPCOMING_CATEGORIES,
}

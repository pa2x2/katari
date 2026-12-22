package app.katari.core.common

import app.katari.core.common.navigation.toHomeNavigationPrimaryTabs
import app.katari.core.common.navigation.toHomeNavigationPrimaryTabsPreferenceValue
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.getEnum

class CustomPreferences(
    private val preferenceStore: PreferenceStore,
) {
    companion object {
        const val HOME_SCREEN_STARTUP_TAB_KEY = "home_screen_startup_tab"
        const val HOME_SCREEN_TABS_KEY = "home_screen_tabs"
        const val HOME_SCREEN_TAB_ORDER_KEY = "home_screen_tab_order"
        const val HOME_SCREEN_PRIMARY_TABS_KEY = "home_screen_primary_tabs"
        const val HOME_SCREEN_NAVIGATION_DRAFT_KEY = "home_screen_navigation_draft"
        const val BROWSE_LONG_PRESS_ACTION_KEY = "browse_long_press_action"
        const val BROWSE_LONG_PRESS_ACTION_OVERRIDES_KEY = "browse_long_press_action_overrides"
        const val SINGLE_TITLE_OPENING_KEY = "single_title_opening"
        const val SINGLE_TITLE_OPENING_OVERRIDES_KEY = "single_title_opening_overrides"

        val profileKeys = setOf(
            HOME_SCREEN_STARTUP_TAB_KEY,
            HOME_SCREEN_TABS_KEY,
            HOME_SCREEN_TAB_ORDER_KEY,
            HOME_SCREEN_PRIMARY_TABS_KEY,
            BROWSE_LONG_PRESS_ACTION_KEY,
            BROWSE_LONG_PRESS_ACTION_OVERRIDES_KEY,
        )
    }

    val homeScreenStartupTab: Preference<HomeScreenTabs> = preferenceStore.getEnum(
        HOME_SCREEN_STARTUP_TAB_KEY,
        HomeScreenTabs.Library,
    )

    val homeScreenTabs: Preference<Set<String>> = preferenceStore.getStringSet(
        HOME_SCREEN_TABS_KEY,
        defaultHomeScreenTabs(),
    )

    val homeScreenTabOrder: Preference<List<HomeScreenTabs>> = preferenceStore.getObjectFromString(
        HOME_SCREEN_TAB_ORDER_KEY,
        defaultHomeScreenTabOrder(),
        serializer = { it.toHomeScreenTabOrderPreferenceValue() },
        deserializer = { it.toHomeScreenTabOrder() },
    )

    val homeScreenPrimaryTabs: Preference<List<HomeScreenTabs>> = preferenceStore.getObjectFromString(
        HOME_SCREEN_PRIMARY_TABS_KEY,
        emptyList(),
        serializer = { it.toHomeNavigationPrimaryTabsPreferenceValue() },
        deserializer = { it.toHomeNavigationPrimaryTabs() },
    )

    val homeScreenNavigationDraft: Preference<String> = preferenceStore.getString(
        HOME_SCREEN_NAVIGATION_DRAFT_KEY,
        "",
    )

    val browseLongPressActionPriority: Preference<List<BrowseLongPressAction>> = preferenceStore.getObjectFromString(
        BROWSE_LONG_PRESS_ACTION_KEY,
        defaultBrowseLongPressActionPriority(),
        serializer = { it.toBrowseLongPressActionPriorityPreferenceValue() },
        deserializer = { it.toBrowseLongPressActionPriority() },
    )

    val browseLongPressActionOverrides: Preference<Map<Long, List<BrowseLongPressAction>>> =
        preferenceStore.getObjectFromString(
            BROWSE_LONG_PRESS_ACTION_OVERRIDES_KEY,
            emptyMap(),
            serializer = { it.toBrowseLongPressActionOverridesPreferenceValue() },
            deserializer = { it.toBrowseLongPressActionOverrides() },
        )

    fun browseLongPressActionPriority(sourceId: Long): List<BrowseLongPressAction> {
        return browseLongPressActionPriorityForSource(
            sourceId = sourceId,
            defaultPriority = browseLongPressActionPriority.get(),
            overrides = browseLongPressActionOverrides.get(),
        )
    }

    fun setBrowseLongPressActionOverride(sourceId: Long, priority: Collection<BrowseLongPressAction>) {
        browseLongPressActionOverrides.set(
            browseLongPressActionOverrides.get() +
                (sourceId to sanitizeBrowseLongPressActionPriority(priority)),
        )
    }

    fun clearBrowseLongPressActionOverride(sourceId: Long) {
        browseLongPressActionOverrides.set(browseLongPressActionOverrides.get() - sourceId)
    }

    val singleTitleOpening: Preference<SingleTitleOpening> = preferenceStore.getEnum(
        SINGLE_TITLE_OPENING_KEY,
        SingleTitleOpening.CONTENT,
    )

    val singleTitleOpeningOverrides: Preference<Map<Long, SingleTitleOpening>> = preferenceStore.getObjectFromString(
        SINGLE_TITLE_OPENING_OVERRIDES_KEY,
        emptyMap(),
        serializer = { it.toSingleTitleOpeningOverridesPreferenceValue() },
        deserializer = { it.toSingleTitleOpeningOverrides() },
    )

    fun singleTitleOpening(sourceId: Long): SingleTitleOpening =
        singleTitleOpeningOverrides.get()[sourceId] ?: singleTitleOpening.get()

    /** Null follows the profile's choice. */
    fun setSingleTitleOpeningOverride(sourceId: Long, opening: SingleTitleOpening?) {
        val others = singleTitleOpeningOverrides.get() - sourceId
        singleTitleOpeningOverrides.set(if (opening == null) others else others + (sourceId to opening))
    }

    enum class BrowseLongPressAction {
        LIBRARY_ACTION,
        PREVIEW,
        IMMERSIVE,

        /**
         * Opens the details page of an item whose tap opens its content: the series of a feed's release, or a title that
         * is always one chapter. Skipped where a tap opens the details itself.
         */
        OPEN_SERIES,
    }
}

private val browseLongPressActions = listOf(
    CustomPreferences.BrowseLongPressAction.OPEN_SERIES,
    CustomPreferences.BrowseLongPressAction.LIBRARY_ACTION,
    CustomPreferences.BrowseLongPressAction.PREVIEW,
    CustomPreferences.BrowseLongPressAction.IMMERSIVE,
)

fun defaultBrowseLongPressActionPriority(): List<CustomPreferences.BrowseLongPressAction> {
    return browseLongPressActions.toList()
}

fun browseLongPressActionPriorityForSource(
    sourceId: Long,
    defaultPriority: List<CustomPreferences.BrowseLongPressAction>,
    overrides: Map<Long, List<CustomPreferences.BrowseLongPressAction>>,
): List<CustomPreferences.BrowseLongPressAction> {
    return overrides[sourceId] ?: defaultPriority
}

fun sanitizeBrowseLongPressActionPriority(
    priority: Collection<CustomPreferences.BrowseLongPressAction>,
): List<CustomPreferences.BrowseLongPressAction> {
    val saved = priority.distinct().filter { it in browseLongPressActions }
    val missing = browseLongPressActions.filterNot { it in saved }
    // An action added since the priority was saved goes before the library action, which is always available, so no
    // action after it is ever used
    val at = saved.indexOf(CustomPreferences.BrowseLongPressAction.LIBRARY_ACTION).takeIf { it >= 0 } ?: saved.size
    return saved.take(at) + missing + saved.drop(at)
}

fun Collection<CustomPreferences.BrowseLongPressAction>.toBrowseLongPressActionPriorityPreferenceValue(): String {
    return sanitizeBrowseLongPressActionPriority(this).joinToString(",") { it.name }
}

fun String.toBrowseLongPressActionPriority(): List<CustomPreferences.BrowseLongPressAction> {
    if (isBlank()) return defaultBrowseLongPressActionPriority()

    return sanitizeBrowseLongPressActionPriority(
        split(',').mapNotNull { serializedAction ->
            when (serializedAction) {
                "MANGA_PREVIEW" -> CustomPreferences.BrowseLongPressAction.PREVIEW
                else -> CustomPreferences.BrowseLongPressAction.entries.find { it.name == serializedAction }
            }
        },
    )
}

fun Map<Long, List<CustomPreferences.BrowseLongPressAction>>.toBrowseLongPressActionOverridesPreferenceValue(): String {
    return entries
        .sortedBy { it.key }
        .joinToString(";") { (sourceId, priority) ->
            "$sourceId:${priority.toBrowseLongPressActionPriorityPreferenceValue()}"
        }
}

fun String.toBrowseLongPressActionOverrides(): Map<Long, List<CustomPreferences.BrowseLongPressAction>> {
    if (isBlank()) return emptyMap()

    return split(';').mapNotNull { serializedOverride ->
        val sourceId = serializedOverride.substringBefore(':').toLongOrNull() ?: return@mapNotNull null
        val serializedPriority = serializedOverride.substringAfter(':', missingDelimiterValue = "")
        val parsedActions = serializedPriority.split(',').mapNotNull { serializedAction ->
            CustomPreferences.BrowseLongPressAction.entries.find { it.name == serializedAction }
        }
        if (parsedActions.isEmpty()) return@mapNotNull null
        sourceId to sanitizeBrowseLongPressActionPriority(parsedActions)
    }.toMap()
}

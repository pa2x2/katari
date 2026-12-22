package eu.kanade.tachiyomi

import eu.kanade.tachiyomi.source.MangaContentRatingLimit
import eu.kanade.tachiyomi.source.model.SManga
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/**
 * Shared runtime surface for extensions.
 */
@Suppress("UNUSED")
object AppInfo {
    fun getVersionCode(): Int = readAppBuildInt("VERSION_CODE") ?: 0

    fun getVersionName(): String = readAppBuildString("VERSION_NAME") ?: "0"

    /**
     * The highest rating the person allows in the app, for sources whose site filters by it. Read when a request is
     * made, so results already loaded don't change with it.
     *
     * @since tachiyomix 1.7
     */
    fun getMaxContentRating(): SManga.ContentRating = Injekt.get<MangaContentRatingLimit>().highest

    private fun readAppBuildInt(fieldName: String): Int? {
        return (readAppBuildField(fieldName) as? Number)?.toInt()
    }

    private fun readAppBuildString(fieldName: String): String? {
        return readAppBuildField(fieldName) as? String
    }

    private fun readAppBuildField(fieldName: String): Any? {
        return runCatching {
            Class.forName("eu.kanade.tachiyomi.BuildConfig")
                .getField(fieldName)
                .get(null)
        }.getOrNull()
    }
}

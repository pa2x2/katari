package app.katari.ui.link

import app.katari.core.platform.locale.AppLocaleStore
import dev.zacsweers.metro.Inject
import tachiyomi.core.common.Constants

/**
 * Tells the website which language the app is in, as the browser may prefer another. The website sends the visitor on to
 * the page in that language, or stays in English where it has none, so the app needn't know what is translated.
 */
@Inject
class WebsiteLinks(private val appLocale: AppLocaleStore) {
    /** [url] as it is opened: changed only when it leads to the website. */
    fun inAppLanguage(url: String): String {
        val language = appLocale.current?.substringBefore('-')
        if (language == null || !url.startsWith(Constants.URL_WEBSITE)) return url
        val section = url.indexOf('#').takeIf { it >= 0 } ?: url.length
        return "${url.substring(0, section)}?lang=$language${url.substring(section)}"
    }
}

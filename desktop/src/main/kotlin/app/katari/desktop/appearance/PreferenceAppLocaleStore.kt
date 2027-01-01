package app.katari.desktop.appearance

import app.katari.core.metro.BasePreferenceStore
import app.katari.core.platform.locale.AppLocaleStore
import app.katari.desktop.application.AppRestart
import dev.zacsweers.metro.Inject
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.i18n.locale.appLocaleFor
import tachiyomi.i18n.locale.replaceRemovedPick
import java.util.Locale

/**
 * The language picked for the app, kept on the base store: it applies before any profile opens, to every window of
 * the run. [applyAtStart] makes it the JVM's default locale, which the app's strings and formats are read in, before
 * the first window composes; text already shown can't change language, so a new pick applies once the app restarts.
 * Without a pick the default stays the system's, unless the app only has its language as another region writes it.
 */
@Inject
class PreferenceAppLocaleStore(
    @BasePreferenceStore store: PreferenceStore,
    private val restart: AppRestart,
) : AppLocaleStore {
    // Empty while the app follows the system's language
    private val languageTag = store.getString("app_language", "")

    override val current: String?
        get() = Locale.getDefault().toLanguageTag()

    override val picked: String?
        get() = languageTag.get().ifEmpty { null }

    override val appliesAtOnce: Boolean = false

    override fun set(languageTag: String?) {
        this.languageTag.set(languageTag.orEmpty())
    }

    override fun restartToApply() {
        restart.request()
    }

    fun applyAtStart() {
        replaceRemovedPick()
        val system = Locale.getDefault()
        val locale = picked?.let(Locale::forLanguageTag) ?: appLocaleFor(system) ?: return
        // Setting it, even to itself, drops the formats a system may have of another region
        if (locale != system) Locale.setDefault(locale)
    }
}

package app.katari.sync.server.web.page.localsource.editor

import kotlinx.html.SELECT
import kotlinx.html.option
import java.text.Collator
import java.util.Locale

/** Every language a title or track can be in, by its English name, with [none] first. */
internal fun SELECT.languageOptions(none: String = "Not set") {
    option {
        value = ""
        +none
    }
    LANGUAGES.forEach { (tag, name) ->
        option {
            value = tag
            +name
        }
    }
}

private val LANGUAGES: List<Pair<String, String>> by lazy {
    // Those that are written or spoken differently enough for files to say which
    val regional = listOf("en-GB", "en-US", "es-419", "es-ES", "fr-CA", "pt-BR", "pt-PT", "zh-Hans", "zh-Hant")
    // Java lists some languages by an older code as well
    val languages = Locale.getISOLanguages().filter { Locale.forLanguageTag(it).toLanguageTag() == it }
    (languages + "fil" + regional)
        .map { it to Locale.forLanguageTag(it).getDisplayName(Locale.ENGLISH) }
        .filter { (tag, name) -> name != tag }
        .sortedWith(compareBy(Collator.getInstance(Locale.ENGLISH)) { it.second })
}

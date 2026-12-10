package app.katari.subtitlesearch.api.service

import app.katari.language.api.tag.LanguageTag
import app.katari.subtitlesearch.api.account.SubtitleAccount
import dev.icerock.moko.resources.StringResource
import kotlinx.coroutines.flow.StateFlow

@JvmInline
value class SubtitleServiceId(val value: String) {
    init {
        require(ID_PATTERN.matches(value)) { "Invalid subtitle service id: '$value'" }
    }

    private companion object {
        val ID_PATTERN = Regex("""[a-z][a-z0-9]*(?:[.-][a-z0-9]+)*""")
    }
}

/** A service subtitles are searched and downloaded from, as the player and Settings show it. */
interface SubtitleService {
    val id: SubtitleServiceId

    /** The service's own name, such as "OpenSubtitles". */
    val name: String

    /** What the service finds and what searching sends it, shown under its switch in Settings. */
    val summary: StringResource

    /** The credit the service's terms ask for wherever its subtitles are searched or picked. */
    val credit: SubtitleServiceCredit

    /** The languages the service keeps subtitles in, which a search can ask for. */
    val languages: List<LanguageTag>

    /** null for a service used without an account. */
    val account: SubtitleAccount?

    /** null until the service told how many downloads are left, and for a service without a limit. */
    val downloads: StateFlow<DailyDownloads?>
}

/** "Subtitles provided by [name]", with [name] linking to [url]. */
data class SubtitleServiceCredit(val name: String, val url: String)

package app.katari.entry.interactions.newchapters

import app.katari.entry.interactions.chapterwork.EntryChapterWorkKind
import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.library.model.EntryRuleMode

/**
 * What happens to an entry's new chapters: whether automatic download takes them and which kinds of chapter work do,
 * each as the entry chose or, while it follows them, as the library's rules decide.
 */
interface EntryNewChaptersFeature {
    /** [entry]'s choices and what they lead to now; none for an entry whose type has no automatic download. */
    fun observe(entry: Entry): Flow<EntryNewChapters?>

    /** Each action that applies to any of [entries], download first, with the choice they share for it. */
    suspend fun sharedChoices(entries: List<Entry>): List<EntryNewChapterSharedChoice>

    /**
     * Sets [mode] for [action] on those of [entries] it applies to. Chapter work set to always also needs the new
     * chapters downloaded, so it sets download to always for those whose new chapters otherwise aren't.
     *
     * @return the entries whose download it set to always that way.
     */
    suspend fun setMode(entries: List<Entry>, action: EntryNewChapterAction, mode: EntryRuleMode): List<Entry>
}

sealed interface EntryNewChapterAction {
    val id: String

    data object Download : EntryNewChapterAction {
        override val id = "download"
    }

    data class Work(val kind: EntryChapterWorkKind) : EntryNewChapterAction {
        override val id: String get() = kind.id
    }
}

/**
 * [mode] is null where the entries the action applies to differ; [turnedOff] whether a setting of their own turns the
 * kind of chapter work off for every one of them, which keeps [mode] from being changed until one turns it on.
 */
data class EntryNewChapterSharedChoice(
    val action: EntryNewChapterAction,
    val mode: EntryRuleMode?,
    val turnedOff: Boolean,
)

/** An entry's choices about its new chapters: download first, then each kind of chapter work that applies to it. */
data class EntryNewChapters(
    val download: EntryNewChapterDownload,
    val work: List<EntryNewChapterWork>,
)

data class EntryNewChapterDownload(val mode: EntryRuleMode, val rule: EntryAutomaticDownloadRule) {
    val downloads: Boolean get() = rule.downloads
}

/**
 * [worksOn] whether the kind takes the new chapters automatic download fetches; [onByDefault] whether Settings turn it
 * on for entries that follow the library's rules; [turnedOff] whether a setting of the entry's own turns the kind off,
 * which keeps [mode] from being changed until it turns it on.
 */
data class EntryNewChapterWork(
    val kind: EntryChapterWorkKind,
    val mode: EntryRuleMode,
    val worksOn: Boolean,
    val onByDefault: Boolean,
    val turnedOff: Boolean,
)

/** Which rule decides whether automatic download takes an entry's new chapters. */
sealed interface EntryAutomaticDownloadRule {
    val downloads: Boolean

    /** Only entries in the library are downloaded automatically, whatever they chose. */
    data object NotInLibrary : EntryAutomaticDownloadRule {
        override val downloads = false
    }

    data object EntryAlways : EntryAutomaticDownloadRule {
        override val downloads = true
    }

    data object EntryNever : EntryAutomaticDownloadRule {
        override val downloads = false
    }

    /** Automatic download is switched off for entries that follow the rules. */
    data object SwitchedOff : EntryAutomaticDownloadRule {
        override val downloads = false
    }

    /** Switched on, with no category included and the entry in none excluded. */
    data object AllCategories : EntryAutomaticDownloadRule {
        override val downloads = true
    }

    data class CategoryIncluded(val categoryId: Long) : EntryAutomaticDownloadRule {
        override val downloads = true
    }

    data class CategoryExcluded(val categoryId: Long) : EntryAutomaticDownloadRule {
        override val downloads = false
    }

    /** Only some categories are included, and the entry is in none of them. */
    data object NotIncluded : EntryAutomaticDownloadRule {
        override val downloads = false
    }
}

package app.katari.sync.server.web.page.activity

/**
 * The areas the Activity page counts kinds of records in, in the order it lists them. [slug] is the area's value in
 * the page's data filter.
 */
internal enum class ActivityArea(val label: String, val slug: String) {
    Profiles("profiles", "profiles"),
    Library("library", "library"),
    Categories("categories", "categories"),
    Reading("reading", "reading"),
    Statistics("statistics", "statistics"),
    TitleSettings("title settings", "title-settings"),
    Settings("settings", "settings"),
    Extensions("extensions", "extensions"),
    Sync("sync", "sync"),
    Other("other", "other"),
    ;

    companion object {
        fun bySlug(slug: String?): ActivityArea? = entries.find { it.slug == slug }
    }
}

/** A kind of record as the page names it; [isKnown] is false for one this server doesn't know, named as stored. */
internal class ActivityKind(val area: ActivityArea, val name: String, val isKnown: Boolean)

/**
 * The kinds of records the apps sync, by the names the apps give them (`RecordEnvelope.kind` in the protocol, listed
 * in the client's `SyncKinds`). The server stores a kind without having to know it, so one a newer app syncs is
 * still counted, under [ActivityArea.Other] by its stored name.
 */
internal fun activityKind(kind: String): ActivityKind =
    KINDS[kind]?.let { (area, name) -> ActivityKind(area, name, isKnown = true) }
        ?: ActivityKind(ActivityArea.Other, kind, isKnown = false)

private val KINDS: Map<String, Pair<ActivityArea, String>> = mapOf(
    "profile" to (ActivityArea.Profiles to "profiles"),
    "entry" to (ActivityArea.Library to "titles"),
    "entry.replacement" to (ActivityArea.Library to "migrations and moves"),
    "merge.member" to (ActivityArea.Library to "titles in merges"),
    "library.update" to (ActivityArea.Library to "library updates"),
    "local.title" to (ActivityArea.Library to "local titles"),
    "local.file" to (ActivityArea.Library to "files of local titles"),
    "local.holding" to (ActivityArea.Library to "what each device has of local titles"),
    "local.library-request" to (ActivityArea.Library to "devices chosen for local titles"),
    "category" to (ActivityArea.Categories to "categories"),
    "category.membership" to (ActivityArea.Categories to "titles in categories"),
    "category.update-rules" to (ActivityArea.Categories to "category update rules"),
    "chapter" to (ActivityArea.Reading to "chapters"),
    "progress" to (ActivityArea.Reading to "reading positions"),
    "history" to (ActivityArea.Reading to "history entries"),
    "feed.state" to (ActivityArea.Reading to "places in feeds"),
    "activity.session" to (ActivityArea.Statistics to "reading sessions"),
    "activity.segment" to (ActivityArea.Statistics to "session parts"),
    "activity.completion" to (ActivityArea.Statistics to "finished chapters"),
    "statistics.epoch" to (ActivityArea.Statistics to "statistics restarts"),
    "statistics.year-recap-opened" to (ActivityArea.Statistics to "year recaps opened"),
    "entry.update-mode" to (ActivityArea.TitleSettings to "update modes"),
    "entry.language-choice" to (ActivityArea.TitleSettings to "chapter languages"),
    "entry.new-chapter-mode" to (ActivityArea.TitleSettings to "new chapter choices"),
    "entry.excluded-scanlator" to (ActivityArea.TitleSettings to "excluded scanlators"),
    "entry.viewer-setting" to (ActivityArea.TitleSettings to "viewer settings"),
    "entry.download-preferences" to (ActivityArea.TitleSettings to "download preferences"),
    "entry.translation-languages" to (ActivityArea.TitleSettings to "translation languages"),
    "entry.intro-times-pick" to (ActivityArea.TitleSettings to "intro times picks"),
    "entry.theintrodb-pick" to (ActivityArea.TitleSettings to "series and film matches"),
    "entry.playback-preferences" to (ActivityArea.TitleSettings to "playback preferences"),
    "entry.subtitle-look" to (ActivityArea.TitleSettings to "subtitle looks"),
    "entry.player-quality" to (ActivityArea.TitleSettings to "video qualities"),
    "entry.chapter-view" to (ActivityArea.TitleSettings to "chapter filters and sorting"),
    "episode.subtitle-timing" to (ActivityArea.TitleSettings to "subtitle timings"),
    "episode.added-subtitle" to (ActivityArea.TitleSettings to "added subtitles"),
    "setting.profile" to (ActivityArea.Settings to "profile settings"),
    "setting.profile.chosen" to (ActivityArea.Settings to "profile settings each device chooses"),
    "setting.shared" to (ActivityArea.Settings to "app settings"),
    "setting.shared.chosen" to (ActivityArea.Settings to "app settings each device chooses"),
    "setting.source" to (ActivityArea.Settings to "source settings"),
    "font.imported" to (ActivityArea.Settings to "fonts"),
    "upscaler.model" to (ActivityArea.Settings to "upscaling models"),
    "extension.repository" to (ActivityArea.Extensions to "extension repositories"),
    "extension.installed" to (ActivityArea.Extensions to "installed extensions"),
    "device.sync-choices" to (ActivityArea.Sync to "what each device syncs"),
    "question.migration" to (ActivityArea.Sync to "migration questions"),
    "question.notes" to (ActivityArea.Sync to "notes questions"),
    "question.profile-deletion" to (ActivityArea.Sync to "profile deletion questions"),
)

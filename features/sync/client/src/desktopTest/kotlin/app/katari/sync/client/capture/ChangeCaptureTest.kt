package app.katari.sync.client.capture

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.katari.sync.client.SyncTestDevice
import app.katari.sync.client.kind.SyncKinds
import app.katari.sync.client.kind.entrychoice.PlayerQualityKind
import eu.kanade.domain.source.model.FeedItemRef
import eu.kanade.tachiyomi.source.entry.EntryType
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import tachiyomi.data.category.CategoryRepositoryImpl
import tachiyomi.data.entry.AddedSubtitleRepositoryImpl
import tachiyomi.data.entry.EntryChapterRepositoryImpl
import tachiyomi.data.entry.EntryProgressRepositoryImpl
import tachiyomi.data.entry.EntryRepositoryImpl
import tachiyomi.data.entry.SubtitleTimingRepositoryImpl
import tachiyomi.data.history.HistoryRepositoryImpl
import tachiyomi.data.library.update.LibraryUpdateReportRepositoryImpl
import tachiyomi.data.source.feed.FeedStateRepositoryImpl
import tachiyomi.data.statistics.recap.StatisticsRecapRepositoryImpl
import tachiyomi.domain.category.model.NewCategory
import tachiyomi.domain.entry.model.AddedSubtitle
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.EntryProgressLocator
import tachiyomi.domain.entry.model.EntryProgressState
import tachiyomi.domain.entry.model.SubtitleTiming
import tachiyomi.domain.history.model.HistoryUpdate
import tachiyomi.domain.history.model.activity.HistoryCompletionCause
import tachiyomi.domain.history.model.activity.HistoryCompletionUpdate
import tachiyomi.domain.library.update.model.LibraryUpdateTrigger
import java.io.File
import java.util.Date

class ChangeCaptureTest {

    @TempDir
    lateinit var directory: File

    @Test
    fun `writes are captured only while sync is on, and refreshes and cache removal are no change`() = runTest {
        SyncTestDevice(directory.resolve("device.db")).use { device ->
            device.sql(
                "INSERT INTO source_identities(local_key, id_scheme, external_id) VALUES (-2, 'aniyomi', 777)",
                "INSERT INTO profiles(_id, uuid, name, color_seed, position) VALUES (2, 'second', 'Second', 0, 1)",
                """
                INSERT INTO entries(_id, profile_id, source, url, title, favorite, date_added, type)
                VALUES (1, 1, -2, '/show', 'Show', 1, 1000, 'anime'), (2, 1, -2, '/other', 'Other', 1, 0, 'anime'),
                    (3, 1, 0, 'folder', 'Local', 1, 0, 'manga'), (4, 1, -2, '/browsed', 'Browsed', 0, 0, 'anime')
                """,
                "INSERT INTO chapters(_id, entry_id, url, name) VALUES (10, 1, '/show/1', 'Episode 1')",
                "INSERT INTO chapters(_id, entry_id, url, name) VALUES (12, 1, '/show/0', 'Recap')",
                "INSERT INTO chapters(_id, entry_id, url, name) VALUES (13, 1, '/show/00', 'Second recap')",
                "INSERT INTO chapters(_id, entry_id, url, name) VALUES (11, 3, 'folder/1', 'Local chapter')",
                "INSERT INTO chapters(_id, entry_id, url, name) VALUES (14, 4, '/browsed/1', 'Browsed episode')",
            )
            val entries = EntryRepositoryImpl(device.handler, device.defaultProfile)
            val chapters = EntryChapterRepositoryImpl(device.handler, device.defaultProfile)
            val categories = CategoryRepositoryImpl(device.handler, device.defaultProfile)
            val history = HistoryRepositoryImpl(device.handler, device.defaultProfile)
            val progress = EntryProgressRepositoryImpl(device.handler)
            val subtitleTimings = SubtitleTimingRepositoryImpl(device.handler)
            val addedSubtitles = AddedSubtitleRepositoryImpl(device.handler)
            val db = device.database

            val _ = entries.updateNotes(1, 1, "Written before sync")
            val _ = chapters.update(chapters.getChapterById(10)!!.copy(read = true))
            categories.insert(NewCategory("Before sync", 0))
            device.outboxKinds().shouldBeEmpty()

            device.startSync(deviceId = 1)
            suspend fun expect(write: String, vararg kinds: String, perform: suspend () -> Unit) {
                device.clearOutbox()
                perform()
                withClue(write) { device.outboxKinds().sorted() shouldBe kinds.sorted() }
                device.drainAll()
            }

            expect("rename profile", "profile") {
                db.profilesQueries.update(
                    name = "Renamed",
                    colorSeed = null,
                    position = null,
                    requiresAuth = null,
                    isArchived = null,
                    id = 2,
                )
            }
            expect("entry notes", "entry") { val _ = entries.updateNotes(1, 1, "Notes") }
            expect("chapter unread", "chapter") {
                val _ = chapters.update(chapters.getChapterById(10)!!.copy(read = false))
            }
            expect("local-source chapter read", "chapter") {
                val _ = chapters.update(chapters.getChapterById(11)!!.copy(read = true))
            }
            expect("progress", "progress") {
                progress.upsert(
                    EntryProgressState(
                        entryId = 1,
                        chapterId = 10,
                        resourceKey = "/show/1",
                        locator = EntryProgressLocator(kind = "time", position = 40),
                        locatorUpdatedAt = 1,
                    ),
                )
            }
            expect("history", "history", "history") {
                history.upsertHistory(HistoryUpdate(chapterId = 10, readAt = Date(5), sessionReadDuration = 60))
                history.upsertHistory(HistoryUpdate(chapterId = 12, readAt = Date(6), sessionReadDuration = 60))
            }
            expect("subtitle timing set, changed and removed", *Array(4) { "episode.subtitle-timing" }) {
                subtitleTimings.set(SubtitleTiming(chapterId = 10, subtitleKey = "external:English", delayMs = 400))
                subtitleTimings.set(SubtitleTiming(chapterId = 10, subtitleKey = "external:English", delayMs = -1500))
                subtitleTimings.delete(10)
                // Kept, so the episode removed by the refresh and the entry removed as cache take one with them
                subtitleTimings.set(SubtitleTiming(chapterId = 12, subtitleKey = "external:English", delayMs = 400))
            }
            expect("subtitle added and removed", *Array(3) { "episode.added-subtitle" }) {
                fun added(chapterId: Long) = AddedSubtitle(
                    id = 0,
                    chapterId = chapterId,
                    service = "opensubtitles",
                    serviceFileId = "123",
                    release = "Show.S01E01.WEB",
                    language = "en",
                    format = "srt",
                    addedAt = 1000,
                )
                addedSubtitles.delete(addedSubtitles.add(added(chapterId = 10)))
                // Kept for the same reason as the timing above
                val _ = addedSubtitles.add(added(chapterId = 12))
            }
            expect("activity session and segments", "activity.session", *Array(3) { "activity.segment" }) {
                db.activityQueries.insertActivitySession("session", 1, 100, 200)
                db.activityQueries.upsertActivitySegment("session", 10, "2026-11-06", "UTC", 100, 200, 100)
                db.activityQueries.upsertActivitySegment("session", 12, "2026-11-06", "UTC", 100, 150, 50)
                db.activityQueries.upsertActivitySegment("session", 13, "2026-11-06", "UTC", 150, 200, 50)
            }
            // The first activity of a profile also starts its statistics.
            expect("completion", "activity.completion", "statistics.epoch") {
                history.recordCompletion(
                    HistoryCompletionUpdate(
                        eventId = "event",
                        entryId = 1,
                        chapterId = 10,
                        sessionId = "session",
                        occurredAtEpochMillis = 200,
                        localDate = "2026-11-06",
                        timeZoneId = "UTC",
                        cause = HistoryCompletionCause.MANUAL,
                    ),
                )
            }
            expect("statistics reset", "statistics.epoch") {
                db.activityQueries.resetStatisticsEpoch(1, 300)
            }
            val recaps = StatisticsRecapRepositoryImpl(device.handler)
            expect("year recap opened", "statistics.year-recap-opened") { recaps.setOpenedYearRecap(1, "2026-so-far") }
            expect("the same year recap opened again") { recaps.setOpenedYearRecap(1, "2026-so-far") }
            expect("the next year recap opened", "statistics.year-recap-opened") {
                recaps.setOpenedYearRecap(1, "2026")
            }
            val feedStates = FeedStateRepositoryImpl(device.handler)
            val browsed = FeedItemRef(4, EntryType.ANIME)
            expect("feed position", "feed.state") {
                feedStates.savePosition(1, "feed", browsed, index = 4, scrollOffset = 0)
            }
            // The offset depends on each screen, and every scroll within one item changes it; items loading above the
            // item move its index without the reader going anywhere
            expect("feed scrolled within the same item, with items loaded above it") {
                feedStates.savePosition(1, "feed", browsed, index = 9, scrollOffset = 120)
            }
            expect("feed picked", "feed.state") { feedStates.select(1, "feed", at = 500) }
            expect("feed removed", "feed.state") { val _ = feedStates.remove(1, "feed") }
            expect("library update started and finished", "library.update", "library.update") {
                val reports = LibraryUpdateReportRepositoryImpl(device.handler, device.defaultProfile)
                reports.startRun(1, startedAt = 100, trigger = LibraryUpdateTrigger.AUTOMATIC, librarySize = 2)
                reports.finishRun(1, startedAt = 100, finishedAt = 200)
            }
            expect("category", "category") { categories.insert(NewCategory("Watching", 0)) }
            expect("category membership", "category.membership") {
                entries.setCategories(1, listOf(categories.getAll(1).single { it.name == "Watching" }.id))
            }
            expect("category update rules", "category.update-rules") {
                db.category_update_rulesQueries.upsert(1, 0, false, true, true, false, false, false, 12)
            }
            expect("entry update mode", "entry.update-mode") {
                db.entry_update_modesQueries.upsert(1, "never")
            }
            expect("excluded scanlator", "entry.excluded-scanlator") {
                db.excluded_scanlatorsQueries.insert(1, 1, "Group")
            }
            expect("viewer setting override", "entry.viewer-setting") {
                db.viewer_setting_overridesQueries.upsert(1, "player", "speed", "1.5", 0)
            }
            expect("download preferences", "entry.download-preferences") {
                db.download_preferencesQueries.upsertInsert(1, "dub", null, null, null, null, "balanced", 0)
            }
            expect("new chapter mode", "entry.new-chapter-mode") {
                db.entry_new_chapter_modesQueries.upsert(1, "download", "always")
            }
            expect("language choice", "entry.language-choice") {
                db.entry_language_choicesQueries.upsert(1, "fr", true)
            }
            expect("translation languages", "entry.translation-languages") {
                db.entry_translation_languagesQueries.upsert(1, "ja", "en", 0)
            }
            expect("intro times pick", "entry.intro-times-pick") {
                db.intro_times_matchesQueries.upsert(1, "", 5, null, "Show", 2020, true, 0, null, null)
            }
            expect("theintrodb pick", "entry.theintrodb-pick") {
                db.media_matchesQueries.upsert(1, "", 5, null, null, "Show", 2020, 1, 1, true, 0)
            }
            expect(
                "playback preferences",
                "entry.playback-preferences",
                "entry.subtitle-look",
                "entry.player-quality",
            ) {
                db.playback_preferencesQueries.upsertInsert(
                    1, "dub", null, null, null, null, "specific_height", 720, null, null, 1.5, null, null, null, null,
                    null,
                    null, false, null, null, null, null, 0,
                )
            }
            expect("user merge", "merge.member", "merge.member") {
                db.merged_entriesQueries.insert(1, 1, 1, 0)
                db.merged_entriesQueries.insert(1, 1, 2, 1)
            }
            expect("replacing migration", "entry.replacement") {
                db.entry_migration_operationsQueries.insert("operation", "fingerprint", 1, 2, 1, "REPLACE", false, 0)
            }
            expect("extension repository", "extension.repository") {
                db.extension_storeQueries.upsert(
                    indexUrl = "https://repo/index.min.json",
                    name = "Repo",
                    badgeLabel = "R",
                    signingKey = null,
                    contactWebsite = "https://repo",
                    contactDiscord = null,
                    format = "tachiyomi",
                    extensionListUrl = null,
                    iconUrl = null,
                )
            }
            expect("install and uninstall an extension", "extension.installed", "extension.installed") {
                db.extension_installsQueries.set("eu.kanade.extension.show", installed = true, changedAt = 1000)
                db.extension_installsQueries.set("eu.kanade.extension.show", installed = false, changedAt = 2000)
            }
            expect("move to another profile", "entry", "entry.replacement", "entry.chapter-view") {
                db.entriesQueries.moveToProfile(destinationProfileId = 2, sourceProfileId = 1, entryId = 2)
            }
            expect("delete categories", "category", "category", "category.membership") {
                categories.delete(categories.getAll(1).single { it.name == "Before sync" }.id)
                categories.delete(categories.getAll(1).single { it.name == "Watching" }.id)
            }
            expect("entry added to the library, with the episode it listed", "entry", "chapter", "entry.chapter-view") {
                device.sql("UPDATE entries SET favorite = 1, date_added = 2000 WHERE _id = 4")
            }
            expect("source refresh listing the back catalogue", "chapter") {
                val _ = entries.updateFromSourceSync(
                    entries.getEntryById(1, 1)!!.copy(title = "Show (TV)", description = "Refreshed"),
                    profileId = 1,
                    updateTitle = true,
                )
                val episode = chapters.getChapterById(10)!!
                // The source no longer lists the recaps, whose history goes with them, and whose time joins one
                // segment without a chapter
                val _ = chapters.applySourceSync(
                    removedIds = listOf(12, 13),
                    updated = listOf(episode.copy(name = "Episode 1: Pilot")),
                    inserted = listOf(
                        EntryChapter.create().copy(entryId = 1, url = "/show/2", name = "Episode 2", dateFetch = 1000),
                    ),
                    listedIds = listOf(10L),
                    afterUpdates = {},
                    afterInserts = {},
                )
            }
            expect("source refresh finding a new release", "chapter") {
                val _ = chapters.applySourceSync(
                    removedIds = emptyList(),
                    updated = emptyList(),
                    inserted = listOf(
                        EntryChapter.create().copy(entryId = 1, url = "/show/3", name = "Episode 3", dateFetch = 2000),
                    ),
                    listedIds = emptyList(),
                    afterUpdates = {},
                    afterInserts = {},
                )
            }
            expect("clear history", "history", "statistics.epoch") {
                val _ = history.clearHistory(clearStatistics = true)
            }
            // Rows that go with their entry, such as clearing the database of entries outside the library
            expect("entry removed as cache") { db.entriesQueries.deleteById(profileId = 1, entryId = 1) }

            val stored = device.pending.next(Long.MAX_VALUE).map { it.kind }
            // Preferences aren't in the database; their kinds have no triggers. A quality picked for a title stays here
            // with the preferred quality, which each device keeps until told otherwise
            stored.toSet() shouldBe
                SyncKinds.all.filter { it.capture.isNotEmpty() && it != PlayerQualityKind }.map { it.name }.toSet()
            withClue("every episode and recap, the new release and the added entry's episode, not the local chapter") {
                stored.count { it == "chapter" } shouldBe 6
            }
        }
    }

    @Test
    fun `a process that starts with sync on captures its first write, before anything resumes`() = runTest {
        val file = directory.resolve("device.db")
        SyncTestDevice(file).use { device ->
            device.sql(
                "INSERT INTO source_identities(local_key, id_scheme, external_id) VALUES (-2, 'aniyomi', 777)",
                """
                INSERT INTO entries(_id, profile_id, source, url, title, favorite, date_added, type)
                VALUES (1, 1, -2, '/show', 'Show', 1, 1000, 'anime')
                """,
                "INSERT INTO chapters(_id, entry_id, url, name) VALUES (10, 1, '/show/1', 'Episode 1')",
            )
            device.startSync(deviceId = 1)
            device.drainAll()
        }
        // As a notification's action that starts the process writes while the app is still starting
        SyncTestDevice(file).use { restarted ->
            val _ = EntryChapterRepositoryImpl(restarted.handler, restarted.defaultProfile).let { chapters ->
                chapters.update(chapters.getChapterById(10)!!.copy(read = true))
            }
            restarted.outboxKinds() shouldBe listOf("chapter")
        }
    }
}

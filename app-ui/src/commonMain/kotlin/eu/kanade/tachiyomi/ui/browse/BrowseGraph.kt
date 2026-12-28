package eu.kanade.tachiyomi.ui.browse

import app.katari.core.common.CustomPreferences
import app.katari.entry.interactions.media.EntryImmersiveFeature
import app.katari.entry.interactions.migration.EntryMigrationFeature
import app.katari.entry.interactions.navigation.EntryOpenFeature
import app.katari.profiles.core.ProfileManager
import app.katari.ui.host.AppPresence
import eu.kanade.domain.source.service.BrowseFeedService
import eu.kanade.domain.source.service.GlobalSourcePreferences
import eu.kanade.domain.source.service.ProfileSourcePreferences
import eu.kanade.tachiyomi.ui.browse.feed.CatalogFeedListing
import eu.kanade.tachiyomi.ui.browse.feed.FeedEntryItems
import eu.kanade.tachiyomi.ui.browse.feed.SourceFeedLoader
import eu.kanade.tachiyomi.ui.browse.source.preferences.SourcePreferencesDestination
import tachiyomi.domain.source.repository.SourceRepository
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.source.local.io.LocalSourceFileSystem
import tachiyomi.source.local.server.LocalTitlePlaces

/** Graph services the browse composables and their long-press settings read outside a view model. */
interface BrowseGraph {
    val appPresence: AppPresence
    val browseFeedService: BrowseFeedService
    val catalogFeedListingFactory: CatalogFeedListing.Factory
    val feedEntryItemsFactory: FeedEntryItems.Factory
    val sourceFeedLoaderFactory: SourceFeedLoader.Factory
    val customPreferences: CustomPreferences
    val entryImmersiveFeature: EntryImmersiveFeature
    val entryMigrationFeature: EntryMigrationFeature
    val entryOpenFeature: EntryOpenFeature
    val localSourceFileSystem: LocalSourceFileSystem
    val localTitlePlaces: LocalTitlePlaces
    val globalSourcePreferences: GlobalSourcePreferences
    val profileManager: ProfileManager
    val profileSourcePreferences: ProfileSourcePreferences
    val sourceManager: SourceManager
    val sourceRepository: SourceRepository
    val sourcePreferencesDestination: SourcePreferencesDestination
}

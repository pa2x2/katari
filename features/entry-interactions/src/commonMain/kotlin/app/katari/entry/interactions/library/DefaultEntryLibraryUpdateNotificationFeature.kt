package app.katari.entry.interactions.library

import app.katari.entry.interactions.download.EntryDownloadActionAvailability
import app.katari.entry.interactions.download.EntryDownloadActionFeature
import app.katari.entry.interactions.navigation.EntryOpenFeature
import app.katari.entry.interactions.presentation.EntryTypePresentationFeature
import app.katari.entry.interactions.state.EntryConsumptionFeature
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.source.entry.UnmeteredSource
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.domain.source.service.awaitInitialized
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToNames

internal class DefaultEntryLibraryUpdateNotificationFeature(
    private val participatingTypes: Set<EntryType>,
    private val presentationFeature: EntryTypePresentationFeature,
    private val openFeature: EntryOpenFeature,
    private val consumptionFeature: EntryConsumptionFeature,
    private val downloadActionFeature: EntryDownloadActionFeature,
    private val sourceManager: SourceManager,
    private val resolveVisibleEntry: suspend (Entry) -> Entry,
    private val queueWarningThreshold: Int = 60,
) : EntryLibraryUpdateNotificationFeature {
    init {
        require(queueWarningThreshold >= 0) { "Library-update queue warning threshold must be non-negative" }
    }

    override suspend fun queueWarning(entries: List<Entry>): EntryLibraryUpdateQueueWarning {
        // Sources that haven't loaded yet would all count as metered
        sourceManager.awaitInitialized()
        val maxEntriesPerMeteredSource = entries
            .groupBy(Entry::source)
            .filterKeys { sourceId -> sourceManager.get(sourceId) !is UnmeteredSource }
            .maxOfOrNull { (_, sourceEntries) -> sourceEntries.size }
            ?: 0
        return if (maxEntriesPerMeteredSource > queueWarningThreshold) {
            EntryLibraryUpdateQueueWarning.Required(maxEntriesPerMeteredSource)
        } else {
            EntryLibraryUpdateQueueWarning.NotRequired
        }
    }

    override suspend fun project(
        updates: List<EntryLibraryUpdateNotificationInput>,
    ): EntryLibraryUpdateNotificationProjection {
        val omissions = mutableListOf<EntryLibraryUpdateNotificationOmission>()
        val participatingUpdates = mutableListOf<EntryLibraryUpdateNotificationInput>()
        updates.groupBy { it.entry.type }.forEach { (type, typeUpdates) ->
            if (type in participatingTypes) {
                participatingUpdates += typeUpdates
            } else {
                omissions += EntryLibraryUpdateNotificationOmission(
                    type = type,
                    updateCount = typeUpdates.size,
                    reason = EntryLibraryUpdateNotificationOmissionReason.NOT_AN_UPDATE_PARTICIPANT,
                )
            }
        }
        // A merged entry gets one notification for all its titles.
        val updatesByVisibleEntry = participatingUpdates
            .map { update -> resolveVisibleEntry(update.entry) to update }
            .groupBy { (visibleEntry) -> visibleEntry.id }
            .values
            .map { resolved -> resolved.first().first to resolved.map { (_, update) -> update } }
        // Only the type tells such entries apart in the shade, as a book and a manga of one series.
        val sharedTitles = updatesByVisibleEntry.map { (visibleEntry) -> visibleEntry }
            .groupBy(Entry::displayTitle)
            .filterValues { sameTitle -> sameTitle.distinctBy(Entry::type).size > 1 }
            .keys
        val items = updatesByVisibleEntry.map { (visibleEntry, updates) ->
            buildNotificationItem(visibleEntry, updates, labelType = visibleEntry.displayTitle in sharedTitles)
        }
        val groups = if (items.isEmpty()) {
            emptyList()
        } else {
            listOf(
                EntryLibraryUpdateNotificationGroup(
                    summary = sharedLibraryUpdateNotificationSummary,
                    updates = items,
                ),
            )
        }
        return EntryLibraryUpdateNotificationProjection(groups = groups, omissions = omissions)
    }

    private fun buildNotificationItem(
        visibleEntry: Entry,
        updates: List<EntryLibraryUpdateNotificationInput>,
        labelType: Boolean,
    ): EntryLibraryUpdateNotificationItem {
        updates.forEach { update ->
            check(visibleEntry.type == update.entry.type) {
                "Visible notification target ${visibleEntry.id} has type ${visibleEntry.type}, " +
                    "but origin ${update.entry.id} has type ${update.entry.type}"
            }
        }
        val type = visibleEntry.type
        val presentation = presentationFeature.presentation(type).presentation
        val vocabulary = presentation.updateNotification
        val children = updates.flatMap(EntryLibraryUpdateNotificationInput::children)
        val hasChildren = children.isNotEmpty()
        val destination = if (hasChildren && openFeature.isApplicable(type)) {
            EntryLibraryUpdateNotificationDestination.OPEN_CHILD
        } else {
            EntryLibraryUpdateNotificationDestination.ENTRY_DETAILS
        }
        val actions = buildSet {
            add(EntryLibraryUpdateNotificationAction.VIEW_ENTRY)
            if (hasChildren && consumptionFeature.isApplicable(type)) {
                add(EntryLibraryUpdateNotificationAction.MARK_CONSUMED)
            }
            val downloadable = updates.all { update ->
                downloadActionFeature.notificationAvailability(
                    entry = update.entry,
                    childCount = children.size,
                ) == EntryDownloadActionAvailability.Available
            }
            if (downloadable) {
                add(EntryLibraryUpdateNotificationAction.DOWNLOAD)
            }
        }
        // Merged with others, a title that is always one chapter is a series as any other
        val isSingleTitle = visibleEntry.singleChapter && children.size == 1
        val titleNames = updates.map { it.entry.displayTitle }.distinct()
        return EntryLibraryUpdateNotificationItem(
            visibleEntry = visibleEntry,
            updates = updates,
            description = vocabulary.describeLibraryUpdate(children, numbered = !isSingleTitle),
            titles = EntryLibraryUpdateNotificationText.StringText(
                MR.strings.in_entry,
                listOf(titleNames.joinToNames()),
            ).takeUnless { titleNames == listOf(visibleEntry.displayTitle) },
            typeLabel = presentation.displayNameLabel.takeIf { labelType },
            destination = destination,
            actions = actions,
            markConsumedLabel = presentation.markAsConsumedLabel,
            viewChildrenLabel = if (isSingleTitle) MR.strings.action_details else vocabulary.viewChildrenLabel,
        )
    }
}

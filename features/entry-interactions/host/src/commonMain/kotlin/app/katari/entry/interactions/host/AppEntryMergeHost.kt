package app.katari.entry.interactions.host

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.katari.entry.interactions.merge.host.EntryMergeConsequenceStatusSnapshot
import app.katari.entry.interactions.merge.host.EntryMergeHost
import app.katari.entry.interactions.merge.host.EntryMergeHostExpectedEntry
import app.katari.entry.interactions.merge.host.EntryMergeHostMemberKey
import app.katari.entry.interactions.merge.host.EntryMergeHostPreparation
import app.katari.entry.interactions.merge.host.EntryMergeHostTransition
import app.katari.entry.interactions.merge.host.EntryMergeHostTransitionResult
import app.katari.entry.interactions.merge.host.EntryMergeMembershipSnapshot
import app.katari.entry.interactions.merge.host.EntryMergePendingConsequence
import app.katari.entry.interactions.merge.host.EntryMergeProfileHost
import app.katari.entry.interactions.merge.host.EntryMergeProfileMoveHostTransition
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import tachiyomi.data.Database
import tachiyomi.data.DatabaseHandler
import tachiyomi.data.entry.EntryMapper
import tachiyomi.data.entry.toColumn
import tachiyomi.data.query.chunkedForSqlQuery
import tachiyomi.domain.entry.model.DuplicateEntryCandidate
import tachiyomi.domain.entry.model.Entry

internal class AppEntryMergeHost(
    private val handler: DatabaseHandler,
    private val duplicateCandidates: AppEntryMergeDuplicateCandidateHost,
    private val defaultChildFlags: () -> Long,
    private val clockMillis: () -> Long = System::currentTimeMillis,
) : EntryMergeHost {
    override fun profile(profileId: Long): EntryMergeProfileHost = ProfileHost(profileId)

    override suspend fun pendingConsequences(limit: Int): List<EntryMergePendingConsequence> {
        require(limit > 0) { "Merge consequence batch size must be positive" }
        return handler.awaitList {
            merge_consequencesQueries.pending(clockMillis(), limit.toLong()) {
                    id,
                    operationId,
                    profileId,
                    entryId,
                    participantId,
                    schemaVersion,
                    payload,
                    attempts,
                ->
                EntryMergePendingConsequence(
                    id = id,
                    operationId = operationId,
                    profileId = profileId,
                    entryId = entryId,
                    participantId = participantId,
                    schemaVersion = schemaVersion.toInt(),
                    payload = payload,
                    attempts = attempts,
                )
            }
        }
    }

    override suspend fun acknowledgeConsequence(consequenceId: String) {
        handler.await { merge_consequencesQueries.acknowledge(consequenceId) }
    }

    override suspend fun recordConsequenceFailure(
        consequenceId: String,
        message: String,
        retryAtMillis: Long,
    ) {
        handler.await {
            merge_consequencesQueries.recordFailure(retryAtMillis, message.take(MAX_ERROR_LENGTH), consequenceId)
        }
    }

    override suspend fun pendingConsequenceCount(operationId: String): Long {
        return handler.awaitOne { merge_consequencesQueries.countByOperation(operationId) }
    }

    override fun observeConsequenceStatus(): Flow<EntryMergeConsequenceStatusSnapshot> {
        return handler.subscribeToOne {
            merge_consequencesQueries.consequenceStatus { pendingCount, failedCount, lastFailure ->
                EntryMergeConsequenceStatusSnapshot(pendingCount, failedCount, lastFailure)
            }
        }
    }

    override suspend fun makeConsequencesRetryable() {
        handler.await { merge_consequencesQueries.makeRetryable() }
    }

    private inner class ProfileHost(
        override val profileId: Long,
    ) : EntryMergeProfileHost {
        override suspend fun entries(entryIds: List<Long>): List<Entry> {
            if (entryIds.isEmpty()) return emptyList()
            val entriesById = handler.await {
                entryIds.distinct().chunkedForSqlQuery()
                    .flatMap { chunk ->
                        entriesQueries.getEntriesByIds(profileId, chunk, EntryMapper::mapEntry).awaitAsList()
                    }
                    .associateBy(Entry::id)
            }
            return entryIds.mapNotNull(entriesById::get)
        }

        override suspend fun resolveEntryIdentity(entry: Entry): Entry? {
            require(entry.profileId == profileId) { "Merge Entry identity belongs to another profile" }
            return handler.awaitOneOrNull {
                entriesQueries.getEntryByUrlAndSource(
                    profileId,
                    entry.url,
                    entry.source,
                    entry.type.name.lowercase(),
                    EntryMapper::mapEntry,
                )
            }
        }

        override suspend fun membership(entryId: Long): EntryMergeMembershipSnapshot? {
            return handler.await { loadMembership(profileId, entryId) }
        }

        override fun observeMembership(entryId: Long): Flow<EntryMergeMembershipSnapshot?> {
            return handler.subscribeToList {
                merged_entriesQueries.getEntriesByEntryId(profileId, entryId, ::MergedEntryRow)
            }.map { rows -> rows.toMembership(profileId) }
        }

        override suspend fun memberships(): List<EntryMergeMembershipSnapshot> {
            return handler.await { loadMemberships(profileId) }
        }

        override fun observeMemberships(): Flow<List<EntryMergeMembershipSnapshot>> {
            return handler.subscribeToList {
                merged_entriesQueries.getAll(profileId, ::MergedEntryRow)
            }.map { rows -> rows.toMemberships(profileId) }
        }

        override suspend fun sourceListing(rootEntryId: Long): List<Long> {
            return handler.awaitList { source_merge_listingsQueries.getByRoot(profileId, rootEntryId) }
        }

        override suspend fun sourceUnlisted(rootEntryId: Long): Set<Long> {
            return handler.awaitList { source_merge_listingsQueries.getUnlistedByRoot(profileId, rootEntryId) }.toSet()
        }

        override suspend fun categoryIds(entryId: Long): List<Long> {
            return handler.awaitList { categoriesQueries.getCategoriesByEntryId(profileId, entryId) }.map { it.id }
        }

        override suspend fun duplicateCandidates(entry: Entry): List<DuplicateEntryCandidate> {
            require(entry.profileId == profileId) { "Merge candidate lookup cannot cross profiles" }
            return duplicateCandidates.candidates(profileId, entry, memberships())
        }

        override fun observeDuplicateCandidates(entry: Flow<Entry>): Flow<List<DuplicateEntryCandidate>> {
            return duplicateCandidates.observeCandidates(profileId, entry, observeMemberships())
        }

        override suspend fun applyTransition(
            transition: EntryMergeHostTransition,
        ): EntryMergeHostTransitionResult {
            require(transition.profileId == profileId) { "Merge transition belongs to another profile" }
            return try {
                handler.await(inTransaction = true) {
                    when (transition) {
                        is EntryMergeHostTransition.CommitEditor -> commitEditor(transition)
                        is EntryMergeHostTransition.ChangeExistingGroup -> changeExistingGroup(transition)
                        is EntryMergeHostTransition.ReplaceForMigration -> replaceForMigration(transition)
                        is EntryMergeHostTransition.RestoreBackupGroup -> restoreBackupGroup(transition)
                        is EntryMergeHostTransition.SyncSourceGroup -> syncSourceGroup(transition)
                    }
                }
            } catch (_: MergeTransitionConflict) {
                EntryMergeHostTransitionResult.Conflict
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                EntryMergeHostTransitionResult.OperationalFailure(retryable = error !is IllegalArgumentException)
            }
        }

        override suspend fun beginProfileMove(
            transition: EntryMergeProfileMoveHostTransition,
        ): EntryMergeHostTransitionResult {
            require(transition.sourceProfileId == profileId) { "Merge Profile Move source belongs to another profile" }
            return try {
                handler.await {
                    beginProfileMove(transition)
                }
            } catch (_: MergeTransitionConflict) {
                EntryMergeHostTransitionResult.Conflict
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                EntryMergeHostTransitionResult.OperationalFailure(retryable = error !is IllegalArgumentException)
            }
        }

        override suspend fun completeProfileMove(
            transition: EntryMergeProfileMoveHostTransition,
        ): EntryMergeHostTransitionResult {
            require(transition.sourceProfileId == profileId) { "Merge Profile Move source belongs to another profile" }
            return try {
                handler.await { completeProfileMove(transition) }
            } catch (_: MergeTransitionConflict) {
                EntryMergeHostTransitionResult.Conflict
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                EntryMergeHostTransitionResult.OperationalFailure(retryable = error !is IllegalArgumentException)
            }
        }

        private suspend fun Database.commitEditor(
            transition: EntryMergeHostTransition.CommitEditor,
        ): EntryMergeHostTransitionResult.Applied {
            val expectedByKey = transition.expected.entries.associateBy { it.key }
            if (expectedByKey.size != transition.expected.entries.size) conflict()
            if (transition.expected.entries.any { it.entry.type != transition.expected.type }) conflict()
            if (transition.orderedEntries.toSet() != expectedByKey.keys) conflict()
            if (transition.orderedEntries.distinct().size != transition.orderedEntries.size) conflict()
            if (transition.target !in expectedByKey) conflict()
            val preparationsByKey = transition.preparations.groupBy(EntryMergeHostPreparation::key)
            if (preparationsByKey.any { (key, preparations) ->
                    key !in expectedByKey || preparations.size != 1 ||
                        !preparations.single().entry.sameMergeIdentity(expectedByKey.getValue(key).entry)
                }
            ) {
                conflict()
            }
            if (transition.consequenceRequests.any { request ->
                    request.memberKey?.let { it !in expectedByKey } == true
                }
            ) {
                conflict()
            }

            transition.expected.entries.forEach { expected -> revalidate(expected) }
            val resolvedIds = transition.expected.entries.associate { expected ->
                expected.key to resolveExpectedEntry(expected, transition.preparations)
            }
            if (transition.consequenceRequests.any { request ->
                    request.entryId?.let { it !in resolvedIds.values } == true
                }
            ) {
                conflict()
            }
            val removed = transition.removedEntries + transition.libraryRemovalEntries
            if (transition.target in removed || removed.any { it !in expectedByKey }) conflict()
            val finalIds = transition.orderedEntries.filterNot(removed::contains).map(resolvedIds::getValue)
            if (finalIds.distinct().size != finalIds.size) conflict()
            validatePersistedGroup(finalIds)

            val previousGroups = transition.expected.entries.mapNotNull { it.membership }
                .distinctBy(EntryMergeMembershipSnapshot::targetEntryId)
            val group = finalIds.takeIf { it.size > 1 }
                ?.let { EntryMergeMembershipSnapshot(profileId, resolvedIds.getValue(transition.target), it) }
            // A merge made anew under another title than its owner is made under the owner first, then changed
            val owned = group?.copy(targetEntryId = resolvedIds.getValue(transition.owner))
                ?.takeIf { it.targetEntryId in finalIds }
            // The merge edited goes on as this one even under a title that only joins it now
            replaceGroups(
                previousGroups.ifEmpty { listOfNotNull(owned) },
                listOfNotNull(group),
                successor = { group },
            )
            val visibleEntryId = group?.targetEntryId ?: finalIds.singleOrNull()
            transition.libraryRemovalEntries.forEach { key ->
                entriesQueries.setFavoriteForProfile(false, profileId, resolvedIds.getValue(key))
            }
            insertConsequences(transition, resolvedIds)
            return EntryMergeHostTransitionResult.Applied(visibleEntryId)
        }

        private suspend fun Database.revalidate(expected: EntryMergeHostExpectedEntry) {
            val persistedId = expected.persistedEntryId
            if (persistedId == null) {
                if (loadByIdentity(profileId, expected.entry) != null) conflict()
                if (expected.membership != null) conflict()
                return
            }
            val actual = loadEntry(profileId, persistedId) ?: conflict()
            if (!actual.sameMergeIdentity(expected.entry) || actual.type != expected.entry.type) conflict()
            if (loadMembership(profileId, persistedId) != expected.membership) conflict()
        }

        private suspend fun Database.resolveExpectedEntry(
            expected: EntryMergeHostExpectedEntry,
            preparations: List<EntryMergeHostPreparation>,
        ): Long {
            val preparation = preparations.singleOrNull { it.key == expected.key }
            val persistedId = expected.persistedEntryId
            if (preparation == null) return persistedId ?: conflict()
            if (!preparation.entry.sameMergeIdentity(expected.entry)) conflict()
            val persisted = loadByIdentity(profileId, preparation.entry) ?: materialize(preparation.entry)
            entriesQueries.prepareForLibrary(
                dateAdded = clockMillis(),
                chapterFlags = defaultChildFlags(),
                profileId = profileId,
                entryId = persisted.id,
            )
            entries_categoriesQueries.deleteByEntryId(profileId, persisted.id)
            preparation.categoryIds.forEach { categoryId ->
                val category = categoriesQueries.getCategory(categoryId, profileId).awaitAsOneOrNull() ?: conflict()
                if (category.id != categoryId) conflict()
                entries_categoriesQueries.insert(profileId, persisted.id, categoryId)
            }
            return persisted.id
        }

        private suspend fun Database.materialize(entry: Entry): Entry {
            entriesQueries.insertNetworkEntry(
                profileId = profileId,
                source = entry.source,
                url = entry.url,
                title = entry.title,
                artist = entry.artist,
                author = entry.author,
                description = entry.description,
                genre = entry.genre,
                status = entry.status.value.toLong(),
                thumbnailUrl = entry.thumbnailUrl,
                favorite = entry.favorite,
                lastUpdate = entry.lastUpdate,
                nextUpdate = entry.nextUpdate,
                initialized = entry.initialized,
                viewerFlags = entry.viewerFlags,
                chapterFlags = entry.chapterFlags,
                coverLastModified = entry.coverLastModified,
                dateAdded = entry.dateAdded,
                updateStrategy = entry.updateStrategy,
                calculateInterval = entry.fetchInterval.toLong(),
                memo = entry.memo,
                type = entry.type.name.lowercase(),
                libraryPinned = entry.favorite && entry.libraryPinned,
                mergedBySource = entry.mergedBySource,
                downloadTitle = entry.downloadTitle,
                backgroundUrl = entry.backgroundUrl,
                contentRating = entry.contentRating?.toColumn(),
                suggestedReadingMode = entry.suggestedReadingMode?.toColumn(),
                alternativeTitles = entry.alternativeTitles,
                language = entry.language,
                originalLanguage = entry.originalLanguage,
                singleChapter = entry.singleChapter,
                length = entry.length?.toColumn(),
                ratingScore = entry.rating?.score?.toLong(),
                ratingVotes = entry.rating?.votes?.toLong(),
                views = entry.counts.views,
                likes = entry.counts.likes,
                followers = entry.counts.followers,
                facts = entry.facts,
                links = entry.links,
            )
            entriesQueries.updateNetworkEntry(
                profileId = profileId,
                source = entry.source,
                url = entry.url,
                title = entry.title,
                artist = entry.artist,
                author = entry.author,
                description = entry.description,
                genre = entry.genre,
                status = entry.status.value.toLong(),
                thumbnailUrl = entry.thumbnailUrl,
                updateStrategy = entry.updateStrategy,
                memo = entry.memo,
                type = entry.type.name.lowercase(),
                updateTitle = entry.title.isNotBlank(),
                updateCover = !entry.thumbnailUrl.isNullOrBlank(),
                updateDetails = entry.initialized,
                mergedBySource = entry.mergedBySource,
                backgroundUrl = entry.backgroundUrl,
                contentRating = entry.contentRating?.toColumn(),
                suggestedReadingMode = entry.suggestedReadingMode?.toColumn(),
                alternativeTitles = entry.alternativeTitles,
                language = entry.language,
                originalLanguage = entry.originalLanguage,
                singleChapter = entry.singleChapter,
                length = entry.length?.toColumn(),
                ratingScore = entry.rating?.score?.toLong(),
                ratingVotes = entry.rating?.votes?.toLong(),
                views = entry.counts.views,
                likes = entry.counts.likes,
                followers = entry.counts.followers,
                facts = entry.facts,
                links = entry.links,
            )
            return entriesQueries.getEntryByUrlAndSource(
                profileId = profileId,
                url = entry.url,
                source = entry.source,
                type = entry.type.name.lowercase(),
                mapper = EntryMapper::mapEntry,
            ).awaitAsOne()
        }

        private suspend fun Database.changeExistingGroup(
            transition: EntryMergeHostTransition.ChangeExistingGroup,
        ): EntryMergeHostTransitionResult.Applied {
            if (loadMembership(profileId, transition.expected.targetEntryId) != transition.expected) conflict()
            if (transition.replacementTargetEntryId == null) {
                if (transition.replacementOrderedEntryIds.isNotEmpty()) conflict()
            } else {
                if (transition.replacementOrderedEntryIds.size < 2) conflict()
                if (transition.replacementTargetEntryId !in transition.replacementOrderedEntryIds) conflict()
                if (transition.replacementOrderedEntryIds.distinct().size !=
                    transition.replacementOrderedEntryIds.size
                ) {
                    conflict()
                }
                if (!transition.expected.orderedEntryIds.containsAll(transition.replacementOrderedEntryIds)) conflict()
                validatePersistedGroup(transition.replacementOrderedEntryIds)
            }
            if (!transition.expected.orderedEntryIds.containsAll(transition.libraryRemovalEntryIds)) conflict()
            if (transition.replacementOrderedEntryIds.any { it in transition.libraryRemovalEntryIds }) conflict()
            if (transition.consequenceRequests.any { request ->
                    request.memberKey != null || request.entryId !in transition.expected.orderedEntryIds
                }
            ) {
                conflict()
            }
            val visibleEntryId = transition.visibleEntryId
            if (
                visibleEntryId != null &&
                (
                    visibleEntryId !in transition.expected.orderedEntryIds ||
                        visibleEntryId in transition.libraryRemovalEntryIds ||
                        loadEntry(profileId, visibleEntryId) == null
                    )
            ) {
                conflict()
            }

            val replacement = transition.replacementTargetEntryId?.let { targetId ->
                EntryMergeMembershipSnapshot(profileId, targetId, transition.replacementOrderedEntryIds)
            }
            replaceGroups(listOf(transition.expected), listOfNotNull(replacement))
            transition.libraryRemovalEntryIds.forEach { entryId ->
                entriesQueries.setFavoriteForProfile(false, profileId, entryId)
            }
            insertConsequences(transition, emptyMap())
            return EntryMergeHostTransitionResult.Applied(transition.visibleEntryId)
        }

        private suspend fun Database.replaceForMigration(
            transition: EntryMergeHostTransition.ReplaceForMigration,
        ): EntryMergeHostTransitionResult.Applied {
            val expectedTargets = transition.expectedGroups.mapTo(mutableSetOf()) { it.targetEntryId }
            if (expectedTargets.size != transition.expectedGroups.size) conflict()
            transition.expectedGroups.forEach { expected ->
                if (loadMembership(profileId, expected.targetEntryId) != expected) conflict()
            }
            val current = loadEntry(profileId, transition.currentEntryId) ?: conflict()
            val replacement = loadEntry(profileId, transition.replacementEntryId) ?: conflict()
            if (current.type != replacement.type) conflict()
            if (transition.expectedGroups.none { transition.currentEntryId in it.orderedEntryIds }) conflict()
            val replacementMembership = loadMembership(profileId, transition.replacementEntryId)
            if (replacementMembership != null && replacementMembership !in transition.expectedGroups) conflict()
            val replacementIds = transition.replacementGroups.flatMap { it.orderedEntryIds }
            if (replacementIds.distinct().size != replacementIds.size) conflict()
            val expectedIds = transition.expectedGroups.flatMapTo(mutableSetOf()) { it.orderedEntryIds }
            if (!expectedIds.containsAll(transition.libraryRemovalEntryIds)) conflict()
            if (transition.replacementEntryId in transition.libraryRemovalEntryIds) conflict()
            transition.replacementGroups.forEach { group ->
                if (group.profileId != profileId) conflict()
                validatePersistedGroup(group.orderedEntryIds)
                if (group.orderedEntryIds.any { entryId ->
                        loadEntry(profileId, entryId)?.type != current.type
                    }
                ) {
                    conflict()
                }
                group.orderedEntryIds.forEach { entryId ->
                    val currentMembership = loadMembership(profileId, entryId)
                    if (currentMembership != null && currentMembership.targetEntryId !in expectedTargets) conflict()
                }
            }

            replaceGroups(
                transition.expectedGroups,
                transition.replacementGroups,
                replacements = mapOf(transition.currentEntryId to transition.replacementEntryId),
            )
            transition.libraryRemovalEntryIds.forEach { entryId ->
                entriesQueries.setFavoriteForProfile(false, profileId, entryId)
            }
            val visible = transition.replacementGroups
                .firstOrNull { transition.replacementEntryId in it.orderedEntryIds }
                ?.targetEntryId
                ?: transition.replacementEntryId
            return EntryMergeHostTransitionResult.Applied(visible)
        }

        private suspend fun Database.restoreBackupGroup(
            transition: EntryMergeHostTransition.RestoreBackupGroup,
        ): EntryMergeHostTransitionResult.Applied {
            if (transition.expectedGroups.map { it.targetEntryId }.distinct().size != transition.expectedGroups.size) {
                conflict()
            }
            transition.expectedGroups.forEach { expected ->
                if (loadMembership(profileId, expected.targetEntryId) != expected) conflict()
            }
            if (transition.orderedEntryIds.size < 2) conflict()
            if (transition.orderedEntryIds.distinct().size != transition.orderedEntryIds.size) conflict()
            if (transition.targetEntryId !in transition.orderedEntryIds) conflict()
            val expectedTargets = transition.expectedGroups.mapTo(mutableSetOf()) { it.targetEntryId }
            transition.orderedEntryIds.forEach { entryId ->
                val membership = loadMembership(profileId, entryId)
                if (membership != null && membership.targetEntryId !in expectedTargets) conflict()
            }
            validatePersistedGroup(transition.orderedEntryIds)

            transition.expectedGroups.forEach { expected ->
                merged_entriesQueries.deleteByTargetId(profileId, expected.targetEntryId)
            }
            // The titles hold their own data as the backup had it, and so does the merge
            insertGroup(
                EntryMergeMembershipSnapshot(
                    profileId,
                    transition.targetEntryId,
                    transition.orderedEntryIds,
                    transition.swappedEntryId?.takeIf {
                        it in transition.orderedEntryIds && it != transition.targetEntryId
                    },
                ),
            )
            return EntryMergeHostTransitionResult.Applied(transition.targetEntryId)
        }

        private suspend fun Database.syncSourceGroup(
            transition: EntryMergeHostTransition.SyncSourceGroup,
        ): EntryMergeHostTransitionResult.Applied {
            val root = loadEntry(profileId, transition.rootEntryId) ?: conflict()
            if (!root.mergedBySource) conflict()
            val currentListing = source_merge_listingsQueries.getByRoot(profileId, root.id).awaitAsList()
            if (currentListing != transition.expectedListing) conflict()
            if (transition.listing.distinct().size != transition.listing.size ||
                root.id in transition.listing
            ) {
                conflict()
            }
            transition.listing.forEach { entryId ->
                if (loadEntry(profileId, entryId)?.type != root.type) conflict()
            }
            val expectedTargets = transition.expectedGroups.mapTo(mutableSetOf()) { it.targetEntryId }
            if (expectedTargets.size != transition.expectedGroups.size) conflict()
            transition.expectedGroups.forEach { expected ->
                if (loadMembership(profileId, expected.targetEntryId) != expected) conflict()
            }
            val groupedIds = transition.groups.flatMap { it.orderedEntryIds }
            if (groupedIds.distinct().size != groupedIds.size) conflict()
            transition.groups.forEach { group ->
                if (group.profileId != profileId || group.orderedEntryIds.size < 2) conflict()
                if (group.targetEntryId !in group.orderedEntryIds) conflict()
                if (group.orderedEntryIds.any { loadEntry(profileId, it)?.type != root.type }) conflict()
                group.orderedEntryIds.forEach { entryId ->
                    val membership = loadMembership(profileId, entryId)
                    if (membership != null && membership.targetEntryId !in expectedTargets) conflict()
                }
            }
            if (transition.libraryAdditionEntryIds.any(transition.libraryRemovalEntryIds::contains)) conflict()
            if (transition.unlisted.any(transition.listing::contains)) conflict()
            transition.libraryAdditionCategoryIds.forEach { categoryId ->
                if (categoriesQueries.getCategory(categoryId, profileId).awaitAsOneOrNull()?.id !=
                    categoryId
                ) {
                    conflict()
                }
            }

            replaceGroups(transition.expectedGroups, transition.groups)
            source_merge_listingsQueries.deleteByRoot(profileId, root.id)
            transition.listing.forEachIndexed { index, entryId ->
                source_merge_listingsQueries.insert(profileId, root.id, entryId, index.toLong())
            }
            source_merge_listingsQueries.deleteUnlistedByRoot(profileId, root.id)
            transition.unlisted.forEach { entryId ->
                source_merge_listingsQueries.insertUnlisted(profileId, root.id, entryId)
            }
            transition.downloadTitles.forEach { (entryId, downloadTitle) ->
                if (entryId !in transition.listing) conflict()
                entriesQueries.setDownloadTitleIfMissing(downloadTitle, entryId, profileId)
            }
            transition.titles.forEach { (entryId, title) ->
                if (entryId !in transition.listing) conflict()
                entriesQueries.setTitle(title, entryId, profileId)
            }
            transition.libraryAdditionEntryIds.forEach { entryId ->
                entriesQueries.prepareForLibrary(
                    dateAdded = clockMillis(),
                    chapterFlags = defaultChildFlags(),
                    profileId = profileId,
                    entryId = entryId,
                )
                entries_categoriesQueries.deleteByEntryId(profileId, entryId)
                transition.libraryAdditionCategoryIds.forEach { categoryId ->
                    entries_categoriesQueries.insert(profileId, entryId, categoryId)
                }
            }
            transition.libraryRemovalEntryIds.forEach { entryId ->
                entriesQueries.setFavoriteForProfile(false, profileId, entryId)
            }
            return EntryMergeHostTransitionResult.Applied(root.id)
        }

        private suspend fun Database.beginProfileMove(
            transition: EntryMergeProfileMoveHostTransition,
        ): EntryMergeHostTransitionResult.Applied {
            if (transition.sourceProfileId == transition.destinationProfileId) conflict()
            val expectedSourceIds = transition.expectedSourceGroups.flatMapTo(mutableSetOf()) { it.orderedEntryIds } +
                transition.expectedStandaloneEntryIds
            if (transition.destinationEntryIdsBySourceEntryId.keys != expectedSourceIds) conflict()
            val sourceEntries = expectedSourceIds.associateWith { entryId ->
                loadEntry(transition.sourceProfileId, entryId) ?: conflict()
            }
            if (transition.expectedSourceEntries.map(Entry::id).toSet() != expectedSourceIds) conflict()
            transition.expectedSourceEntries.forEach { expected ->
                if (!sourceEntries.getValue(expected.id).sameMergeIdentity(expected)) conflict()
            }

            transition.expectedSourceGroups.forEach { expected ->
                if (loadMembership(transition.sourceProfileId, expected.targetEntryId) != expected) conflict()
            }
            transition.expectedStandaloneEntryIds.forEach { entryId ->
                if (loadMembership(transition.sourceProfileId, entryId) != null) conflict()
            }
            transition.expectedDestinationGroups.forEach { expected ->
                if (expected.profileId != transition.destinationProfileId) conflict()
                if (loadMembership(transition.destinationProfileId, expected.targetEntryId) != expected) conflict()
            }
            transition.expectedStandaloneDestinationEntryIds.forEach { entryId ->
                if (loadMembership(transition.destinationProfileId, entryId) != null) conflict()
            }
            val expectedDetachedIds = transition.expectedDestinationGroups
                .flatMapTo(mutableSetOf()) { it.orderedEntryIds } + transition.expectedStandaloneDestinationEntryIds
            if (transition.destinationEntryIdsToDetach.any { it !in expectedDetachedIds }) conflict()

            transition.expectedSourceGroups.forEach { expected ->
                merged_entriesQueries.deleteByTargetId(transition.sourceProfileId, expected.targetEntryId)
            }
            transition.expectedDestinationGroups.forEach { expected ->
                merged_entriesQueries.deleteByTargetId(transition.destinationProfileId, expected.targetEntryId)
            }
            transition.expectedSourceListings.forEach { (rootId, expected) ->
                if (rootId !in expectedSourceIds) conflict()
                val current = source_merge_listingsQueries.getByRoot(transition.sourceProfileId, rootId).awaitAsList()
                if (current != expected) conflict()
                source_merge_listingsQueries.deleteByRoot(transition.sourceProfileId, rootId)
                source_merge_listingsQueries.deleteUnlistedByRoot(transition.sourceProfileId, rootId)
            }

            return EntryMergeHostTransitionResult.Applied(null)
        }

        private suspend fun Database.completeProfileMove(
            transition: EntryMergeProfileMoveHostTransition,
        ): EntryMergeHostTransitionResult.Applied {
            val sourceEntries = transition.expectedSourceEntries.associateBy(Entry::id)
            val destinationIds = transition.destinationEntryIdsBySourceEntryId.values.toList()
            if (destinationIds.distinct().size != destinationIds.size) conflict()
            transition.destinationEntryIdsBySourceEntryId.forEach { (sourceEntryId, destinationEntryId) ->
                val destinationEntry = loadEntry(transition.destinationProfileId, destinationEntryId) ?: conflict()
                if (destinationEntry.type != sourceEntries.getValue(sourceEntryId).type) conflict()
            }
            transition.expectedSourceGroups.forEach { sourceGroup ->
                val destinationIds = transition.destinationEntryIdsBySourceEntryId
                val destinationGroup = EntryMergeMembershipSnapshot(
                    profileId = transition.destinationProfileId,
                    targetEntryId = destinationIds.getValue(sourceGroup.targetEntryId),
                    orderedEntryIds = sourceGroup.orderedEntryIds.map(destinationIds::getValue),
                    swappedEntryId = sourceGroup.swappedEntryId?.let(destinationIds::getValue),
                )
                validatePersistedGroup(transition.destinationProfileId, destinationGroup.orderedEntryIds)
                insertGroup(destinationGroup)
            }
            // Listed titles that stayed behind are left out until the next refresh lists them again
            transition.expectedSourceListings.forEach { (sourceRootId, listing) ->
                val rootId = transition.destinationEntryIdsBySourceEntryId.getValue(sourceRootId)
                val root = loadEntry(transition.destinationProfileId, rootId) ?: conflict()
                if (!root.mergedBySource) return@forEach
                source_merge_listingsQueries.deleteByRoot(transition.destinationProfileId, rootId)
                listing.mapNotNull(transition.destinationEntryIdsBySourceEntryId::get)
                    .filter { it != rootId }
                    .distinct()
                    .forEachIndexed { index, entryId ->
                        source_merge_listingsQueries.insert(
                            transition.destinationProfileId,
                            rootId,
                            entryId,
                            index.toLong(),
                        )
                    }
            }
            return EntryMergeHostTransitionResult.Applied(null)
        }

        private suspend fun Database.validatePersistedGroup(entryIds: List<Long>) {
            if (entryIds.isEmpty()) return
            val entries = entryIds.map { entryId -> loadEntry(profileId, entryId) ?: conflict() }
            if (entries.map(Entry::type).distinct().size != 1) conflict()
        }

        private suspend fun Database.insertConsequences(
            transition: EntryMergeHostTransition,
            resolvedIds: Map<EntryMergeHostMemberKey, Long>,
        ) {
            val requests = when (transition) {
                is EntryMergeHostTransition.CommitEditor -> transition.consequenceRequests
                is EntryMergeHostTransition.ChangeExistingGroup -> transition.consequenceRequests
                is EntryMergeHostTransition.ReplaceForMigration,
                is EntryMergeHostTransition.RestoreBackupGroup,
                is EntryMergeHostTransition.SyncSourceGroup,
                -> emptyList()
            }
            requests.distinctBy { request ->
                val entryId = request.entryId ?: resolvedIds.getValue(checkNotNull(request.memberKey))
                entryId to request.participantId
            }.forEach { request ->
                val entryId = request.entryId ?: resolvedIds.getValue(checkNotNull(request.memberKey))
                val consequenceId = "${transition.operationId}:$entryId:${request.participantId}"
                merge_consequencesQueries.insert(
                    consequenceId = consequenceId,
                    operationId = transition.operationId,
                    profileId = profileId,
                    entryId = entryId,
                    participantId = request.participantId,
                    schemaVersion = request.schemaVersion.toLong(),
                    payload = request.payload,
                    createdAt = clockMillis(),
                )
            }
        }

        private suspend fun Database.validatePersistedGroup(profileId: Long, entryIds: List<Long>) {
            if (entryIds.isEmpty()) return
            val entries = entryIds.map { entryId -> loadEntry(profileId, entryId) ?: conflict() }
            if (entries.map(Entry::type).distinct().size != 1) conflict()
        }
    }

    private companion object {
        const val MAX_ERROR_LENGTH = 2_000
    }
}

private class MergeTransitionConflict : RuntimeException()

private fun conflict(): Nothing = throw MergeTransitionConflict()

private suspend fun Database.loadEntry(profileId: Long, entryId: Long): Entry? {
    return entriesQueries.getEntryById(entryId, profileId, EntryMapper::mapEntry).awaitAsOneOrNull()
}

private suspend fun Database.loadByIdentity(profileId: Long, entry: Entry): Entry? {
    return entriesQueries.getEntryByUrlAndSource(
        profileId,
        entry.url,
        entry.source,
        entry.type.name.lowercase(),
        EntryMapper::mapEntry,
    ).awaitAsOneOrNull()
}

private suspend fun Database.loadMembership(profileId: Long, entryId: Long): EntryMergeMembershipSnapshot? {
    return merged_entriesQueries.getEntriesByEntryId(profileId, entryId, ::MergedEntryRow)
        .awaitAsList()
        .toMembership(profileId)
}

private suspend fun Database.loadMemberships(profileId: Long): List<EntryMergeMembershipSnapshot> {
    return merged_entriesQueries.getAll(profileId, ::MergedEntryRow)
        .awaitAsList()
        .toMemberships(profileId)
}

/**
 * Writes [next] in the place of the merges [previous], handing on what each kept on its main title to its [successor],
 * which goes on as that merge: by default the one whose main title was in it.
 */
private suspend fun Database.replaceGroups(
    previous: List<EntryMergeMembershipSnapshot>,
    next: List<EntryMergeMembershipSnapshot>,
    replacements: Map<Long, Long> = emptyMap(),
    successor: (EntryMergeMembershipSnapshot) -> EntryMergeMembershipSnapshot? = { group ->
        val memberIds = group.orderedEntryIds.mapTo(mutableSetOf()) { replacements[it] ?: it }
        val ownerId = (group.swappedEntryId ?: group.targetEntryId).let { replacements[it] ?: it }
        next.filter { it.targetEntryId in memberIds }.maxByOrNull { ownerId in it.orderedEntryIds }
    },
) {
    previous.forEach { merged_entriesQueries.deleteByTargetId(it.profileId, it.targetEntryId) }
    val swapped = previous.mapNotNull { group ->
        val following = successor(group)
        val swappedId = handOverMergedEntryOwnData(group, following, replacements)
        if (following == null || swappedId == null) null else following.targetEntryId to swappedId
    }.toMap()
    next.forEach { insertGroup(it.copy(swappedEntryId = swapped[it.targetEntryId])) }
}

/**
 * Writes the merge [group], none of whose titles another merge holds. A member may still have a row left alone
 * ([toMembership]), which would keep the merge from being saved, so those go first.
 */
private suspend fun Database.insertGroup(group: EntryMergeMembershipSnapshot) {
    val queries = merged_entriesQueries
    group.orderedEntryIds.forEach { queries.deleteByEntryId(group.profileId, it) }
    group.orderedEntryIds.forEachIndexed { index, entryId ->
        queries.insert(group.profileId, group.targetEntryId, entryId, index.toLong())
    }
    group.swappedEntryId?.let { queries.setSwapped(it, group.profileId, group.targetEntryId) }
}

internal data class MergedEntryRow(val targetEntryId: Long, val entryId: Long, val swappedEntryId: Long? = null)

/**
 * The merge these rows hold, or null when they hold none. One member left alone is no merge either: sync used to lose
 * members of the merges it received, and a device that stopped syncing before that was fixed still has such rows.
 */
private fun List<MergedEntryRow>.toMembership(profileId: Long): EntryMergeMembershipSnapshot? {
    if (size < 2) return null
    val targetId = first().targetEntryId
    if (any { it.targetEntryId != targetId }) conflict()
    val memberIds = map(MergedEntryRow::entryId)
    return EntryMergeMembershipSnapshot(
        profileId = profileId,
        targetEntryId = targetId,
        orderedEntryIds = memberIds,
        swappedEntryId = firstNotNullOfOrNull { it.swappedEntryId }?.takeIf { it in memberIds },
    )
}

internal fun List<MergedEntryRow>.toMemberships(profileId: Long): List<EntryMergeMembershipSnapshot> {
    return groupBy(MergedEntryRow::targetEntryId).values.mapNotNull { it.toMembership(profileId) }
}

private fun Entry.sameMergeIdentity(other: Entry): Boolean {
    return profileId == other.profileId && type == other.type && source == other.source && url == other.url
}

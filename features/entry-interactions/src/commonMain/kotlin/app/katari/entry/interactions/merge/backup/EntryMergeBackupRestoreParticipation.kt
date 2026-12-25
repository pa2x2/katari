package app.katari.entry.interactions.merge.backup

import app.katari.entry.interactions.merge.ENTRY_MERGE_BACKUP_STATE_ID
import app.katari.entry.interactions.merge.EntryMergeBackupFeature
import app.katari.entry.interactions.merge.EntryMergeBackupGroup
import app.katari.entry.interactions.merge.EntryMergeBackupGroupMember
import app.katari.entry.interactions.merge.EntryMergeBackupIdentity
import app.katari.entry.interactions.merge.EntryMergeBackupMember
import app.katari.entry.interactions.merge.EntryMergeBackupSkipReason
import app.katari.entry.interactions.persistence.backup.EntryBackupRestoreEvent
import app.katari.entry.interactions.persistence.backup.EntryBackupRestoreFinalizingEvent
import app.katari.entry.interactions.persistence.backup.EntryBackupRestoreIssue
import app.katari.entry.interactions.persistence.backup.EntryBackupRestoreSessionStateKey
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlin.collections.orEmpty
import kotlin.collections.removeAll

internal class EntryMergeBackupRestoreParticipation(
    private val feature: EntryMergeBackupFeature,
) {
    fun enqueue(event: EntryBackupRestoreEvent, member: EntryMergeBackupMember) {
        val pending = event.session.state(SESSION_STATE_KEY, ::PendingRestoreState).groups
        val key = PendingKey(event.profileId, event.entry.type)
        val target = member.target.withLocalSourceKey(event.session.sourceKeys)
        val identity = EntryMergeBackupIdentity(
            event.entry.source,
            event.entry.url,
            event.entry.type,
        )
        val groups = pending.getOrPut(key) { linkedMapOf() }
        val group = groups.getOrPut(target) { PendingGroup(target, mutableListOf()) }
        group.titles[identity] = event.entry.displayTitle
        group.members.removeAll { it.identity == identity }
        group.members += EntryMergeBackupGroupMember(
            identity,
            member.position,
        )
        if (target == identity) {
            group.swappedWith = member.swappedWith?.withLocalSourceKey(event.session.sourceKeys)
            group.members.removeAll { it.identity == target }
            group.members += EntryMergeBackupGroupMember(
                target,
                member.position,
            )
        }
    }

    suspend fun finalize(event: EntryBackupRestoreFinalizingEvent) {
        val pending = event.session.stateOrNull(SESSION_STATE_KEY) ?: return
        val key = PendingKey(event.profileId, event.type)
        val groups = pending.groups.remove(key)?.values.orEmpty()
        if (pending.groups.isEmpty()) {
            val _ = event.session.remove(SESSION_STATE_KEY)
        }
        if (groups.isEmpty()) return
        val result = feature.restore(
            destinationProfileId = event.profileId,
            groups = groups.map {
                EntryMergeBackupGroup(
                    it.target,
                    it.members.toList(),
                    it.swappedWith,
                )
            },
        )
        val groupsByTarget = groups.associateBy(PendingGroup::target)
        result.skippedGroups.forEach { skipped ->
            val group = groupsByTarget.getValue(skipped.target)
            event.issues.add(
                EntryBackupRestoreIssue(
                    participantId = ENTRY_MERGE_BACKUP_STATE_ID,
                    description = "${group.name()}: merge not restored, ${skipped.reason.explanation()}",
                ),
            )
        }
    }
}

private data class PendingKey(
    val profileId: Long,
    val type: EntryType,
)

private class PendingRestoreState(
    val groups: MutableMap<PendingKey, LinkedHashMap<EntryMergeBackupIdentity, PendingGroup>> = linkedMapOf(),
)

private data class PendingGroup(
    val target: EntryMergeBackupIdentity,
    val members: MutableList<EntryMergeBackupGroupMember>,
    val titles: MutableMap<EntryMergeBackupIdentity, String> = linkedMapOf(),
    var swappedWith: EntryMergeBackupIdentity? = null,
) {
    /** The merged entry's title, or, when the backup lacks it, the titles that were merged into it. */
    fun name(): String = titles[target] ?: titles.values.joinToString()
}

private fun EntryMergeBackupSkipReason.explanation(): String = when (this) {
    EntryMergeBackupSkipReason.MIXED_ENTRY_TYPES -> "as its titles aren't all of one kind"
    EntryMergeBackupSkipReason.MISSING_TARGET -> "as the title the others were merged into wasn't restored"
    EntryMergeBackupSkipReason.INSUFFICIENT_MEMBERS -> "as only one of its titles was restored"
    EntryMergeBackupSkipReason.CONFLICT -> "as its titles changed on this device while the restore ran"
    EntryMergeBackupSkipReason.OPERATIONAL_FAILURE -> "as it couldn't be saved"
}

private val SESSION_STATE_KEY =
    EntryBackupRestoreSessionStateKey<PendingRestoreState>(
        "entry.merge.backup.restore",
    )

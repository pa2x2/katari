package app.katari.model.artifacts.ui.usage

import app.katari.model.artifacts.api.ModelArtifactStore
import app.katari.model.artifacts.api.state.StoredModelArtifact
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf

/** Stored models sorted by what they are for, so storage pages can explain and clean them up. */
data class StoredModels(
    /** Models some feature's settings use now. */
    val inUse: List<InUse>,
    /** Models a feature can use but its settings currently don't. */
    val unused: List<StoredModelArtifact>,
    /** Models no feature of this build asks for, such as those of a removed engine. */
    val obsolete: List<StoredModelArtifact>,
) {
    val totalBytes: Long
        get() = inUse.sumOf { it.artifact.storedBytes } + (unused + obsolete).sumOf { it.storedBytes }

    val obsoleteBytes: Long
        get() = obsolete.sumOf { it.storedBytes }

    val count: Int
        get() = inUse.size + unused.size + obsolete.size

    data class InUse(
        val artifact: StoredModelArtifact,
        val use: ModelArtifactUse,
    )
}

/** The models in this store, sorted by how [users] know and use them, in the store's order within each group. */
fun ModelArtifactStore.observeStoredModels(users: Set<ModelArtifactUser>): Flow<StoredModels> {
    val known = users.flatMapTo(mutableSetOf()) { it.knownModels }
    val uses = if (users.isEmpty()) {
        flowOf(emptyMap())
    } else {
        // A model two features share is said to be used by the first of them
        combine(users.map { it.observeUses() }) { all -> all.reversed().reduce { later, earlier -> later + earlier } }
    }
    return combine(observeStored(), uses) { stored, used ->
        val (knownModels, obsolete) = stored.partition { it.descriptor.id in known }
        val (inUse, unused) = knownModels.partition { it.descriptor.id in used }
        StoredModels(
            inUse = inUse.map { StoredModels.InUse(it, used.getValue(it.descriptor.id)) },
            unused = unused,
            obsolete = obsolete,
        )
    }
}

package app.katari.model.artifacts.ui.usage

import androidx.compose.runtime.Composable
import app.katari.model.artifacts.api.descriptor.ModelArtifactId
import kotlinx.coroutines.flow.Flow

/**
 * A feature that runs downloaded models, telling storage pages which models it can ask for and which its settings use
 * now: a model no feature knows can be freed, and deleting one in use asks first. Each feature contributes one to the
 * app graph's set.
 */
interface ModelArtifactUser {
    /** Every model this build of the feature can ask for, whether or not its settings use it now. */
    val knownModels: Set<ModelArtifactId>

    /** What the feature's settings use each model for now; models they don't use are left out. */
    fun observeUses(): Flow<Map<ModelArtifactId, ModelArtifactUse>>
}

/** What a stored model is used for, as storage pages say it. */
interface ModelArtifactUse {
    /** Under the model, such as the languages it reads. */
    @Composable
    fun label(): String

    /** Before the model is deleted: what asks for it again, and the download of [size] that takes. */
    @Composable
    fun deleteMessage(size: String): String
}

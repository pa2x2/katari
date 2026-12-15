package eu.kanade.presentation.more.settings.screen.imageenhancement

import app.katari.image.enhancement.api.ImageEnhancementFeature
import app.katari.model.artifacts.api.ModelArtifactStore
import app.katari.model.artifacts.ui.usage.ModelArtifactUser

/** Graph entry points of the image enhancement settings. */
interface ImageEnhancementSettingsGraph {
    val imageEnhancementFeature: ImageEnhancementFeature
    val modelArtifactStore: ModelArtifactStore
    val modelArtifactUsers: Set<ModelArtifactUser>
}

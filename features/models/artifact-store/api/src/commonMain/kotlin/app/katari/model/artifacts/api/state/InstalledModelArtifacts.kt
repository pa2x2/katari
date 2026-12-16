package app.katari.model.artifacts.api.state

import app.katari.model.artifacts.api.descriptor.ModelArtifactDescriptor

/**
 * Verified installations of the models a run declared. Runtimes resolve them before every run, so the code that runs
 * a model never observes a missing or partially downloaded one.
 */
class InstalledModelArtifacts(
    installed: List<InstalledModelArtifact>,
) {
    private val byDescriptor = installed.associateBy(InstalledModelArtifact::descriptor)

    operator fun get(descriptor: ModelArtifactDescriptor): InstalledModelArtifact =
        requireNotNull(byDescriptor[descriptor]) {
            "Model ${descriptor.id.value}@${descriptor.revision} was not resolved for this run"
        }
}

package app.katari.model.artifacts.api.preparation

import java.io.File

/**
 * Writes an artifact's prepared files from its downloads, for descriptors whose preparation names [id]. Contributed to
 * the store as a set; it throws when the downloads can't be prepared.
 */
interface ModelArtifactPreparer {
    val id: String

    /** Raised whenever [prepare] would write different files, so installs prepared by an older revision are redone. */
    val revision: Int

    /** Must write every output the descriptor's preparation names. */
    fun prepare(download: (name: String) -> File, output: (name: String) -> File)
}

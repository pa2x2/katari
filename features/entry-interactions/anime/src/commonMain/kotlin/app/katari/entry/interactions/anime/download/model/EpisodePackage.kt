package app.katari.entry.interactions.anime.download.model

import tachiyomi.core.common.storage.ListedStorageFile

/** What one listing of a downloaded episode's folder found. */
internal sealed interface EpisodePackage {
    /** The video is whole; [manifest] is null for a download from before them. */
    class Playable(
        val manifest: AnimeDownloadManifest?,
        /** The folder's files by name, matched regardless of case, without the subtitles that are broken. */
        val files: Map<String, ListedStorageFile>,
        val subtitlesMissing: Boolean = false,
    ) : EpisodePackage

    /** The video is missing some of its files, or they aren't the ones downloaded. */
    class Damaged(val directoryName: String) : EpisodePackage
}

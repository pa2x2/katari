package tachiyomi.source.local.title

import app.katari.localtitle.track.TrackLabel
import tachiyomi.core.common.storage.StorageFile

/** A subtitle or audio file that belongs to an episode's video. */
internal class LocalTrackFile(val file: StorageFile, val label: TrackLabel)

/** The tracks in [folder] named after the video [videoName], as [TrackLabel.of] reads the names. */
internal fun findTracks(folder: StorageFile?, videoName: String, isTrack: (String) -> Boolean): List<LocalTrackFile> =
    folder?.listFiles().orEmpty()
        .mapNotNull { file ->
            val name = file.name?.takeIf(isTrack) ?: return@mapNotNull null
            TrackLabel.of(name, videoName)
                ?.takeIf { !file.isDirectory }
                ?.let { LocalTrackFile(file, it) }
        }
        .sortedBy { it.file.name.orEmpty().lowercase() }

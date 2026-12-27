package app.katari.localtitle.track

import app.katari.localtitle.file.TitleFile

/** A subtitle or audio [file] of a video, with what it says about its track. */
class VideoTrack<out F>(val file: F, val label: TrackLabel)

/** The tracks in [folder] named after its video [videoName], as [TrackLabel.of] reads the names. */
fun <F : TitleFile<F>> findTracks(folder: F, videoName: String, isTrack: (String) -> Boolean): List<VideoTrack<F>> =
    folder.files()
        .filter { !it.isFolder && isTrack(it.name) }
        .mapNotNull { file -> TrackLabel.of(file.name, videoName)?.let { VideoTrack(file, it) } }
        .sortedBy { it.file.name.lowercase() }

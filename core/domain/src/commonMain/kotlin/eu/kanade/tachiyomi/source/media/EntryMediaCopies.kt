package eu.kanade.tachiyomi.source.media

import app.katari.book.api.BookResourceAvailability
import eu.kanade.tachiyomi.source.entry.BookResourceLocation
import eu.kanade.tachiyomi.source.entry.BookSourceResource
import eu.kanade.tachiyomi.source.entry.PlaybackDescriptor
import eu.kanade.tachiyomi.source.entry.PlaybackMarker
import eu.kanade.tachiyomi.source.entry.PlaybackSelection
import eu.kanade.tachiyomi.source.entry.VideoAudioTrack
import eu.kanade.tachiyomi.source.entry.VideoPlaybackOption
import eu.kanade.tachiyomi.source.entry.VideoRequest
import eu.kanade.tachiyomi.source.entry.VideoStream
import eu.kanade.tachiyomi.source.entry.VideoStreamType
import eu.kanade.tachiyomi.source.entry.VideoSubtitle

// The SDK's media classes have no copy, so a property added to one doesn't break extensions built before it. These are
// the app's copy for the ones it edits. Each must pass every constructor property: one left out compiles and silently
// falls back to its default.

fun PlaybackSelection.copy(
    dubKey: String? = this.dubKey,
    serverKey: String? = this.serverKey,
    streamKey: String? = this.streamKey,
    sourceQualityKey: String? = this.sourceQualityKey,
): PlaybackSelection = PlaybackSelection(
    dubKey = dubKey,
    serverKey = serverKey,
    streamKey = streamKey,
    sourceQualityKey = sourceQualityKey,
)

fun PlaybackDescriptor.copy(
    selection: PlaybackSelection = this.selection,
    dubs: List<VideoPlaybackOption> = this.dubs,
    servers: List<VideoPlaybackOption> = this.servers,
    sourceQualities: List<VideoPlaybackOption> = this.sourceQualities,
    streams: List<VideoStream> = this.streams,
): PlaybackDescriptor = PlaybackDescriptor(
    selection = selection,
    dubs = dubs,
    servers = servers,
    sourceQualities = sourceQualities,
    streams = streams,
)

fun VideoRequest.copy(
    url: String = this.url,
    headers: Map<String, String> = this.headers,
): VideoRequest = VideoRequest(
    url = url,
    headers = headers,
)

fun VideoStream.copy(
    request: VideoRequest? = this.request,
    label: String = this.label,
    type: VideoStreamType = this.type,
    mimeType: String? = this.mimeType,
    key: String = this.key,
    height: Int? = this.height,
    bitrate: Long? = this.bitrate,
    subtitles: List<VideoSubtitle> = this.subtitles,
    audioTracks: List<VideoAudioTrack> = this.audioTracks,
    markers: List<PlaybackMarker> = this.markers,
    mpvOptions: Map<String, String> = this.mpvOptions,
): VideoStream = VideoStream(
    request = request,
    label = label,
    type = type,
    mimeType = mimeType,
    key = key,
    height = height,
    bitrate = bitrate,
    subtitles = subtitles,
    audioTracks = audioTracks,
    markers = markers,
    mpvOptions = mpvOptions,
)

fun VideoSubtitle.copy(
    request: VideoRequest = this.request,
    label: String = this.label,
    language: String? = this.language,
    mimeType: String? = this.mimeType,
    key: String = this.key,
    isDefault: Boolean = this.isDefault,
    isForced: Boolean = this.isForced,
): VideoSubtitle = VideoSubtitle(
    request = request,
    label = label,
    language = language,
    mimeType = mimeType,
    key = key,
    isDefault = isDefault,
    isForced = isForced,
)

fun VideoAudioTrack.copy(
    request: VideoRequest = this.request,
    label: String = this.label,
    language: String? = this.language,
    mimeType: String? = this.mimeType,
    type: VideoStreamType = this.type,
    key: String = this.key,
    isDefault: Boolean = this.isDefault,
): VideoAudioTrack = VideoAudioTrack(
    request = request,
    label = label,
    language = language,
    mimeType = mimeType,
    type = type,
    key = key,
    isDefault = isDefault,
)

fun BookSourceResource.copy(
    id: String = this.id,
    title: String? = this.title,
    order: Long? = this.order,
    groupId: String? = this.groupId,
    mediaType: String? = this.mediaType,
    size: Long? = this.size,
    revision: String? = this.revision,
    availability: BookResourceAvailability = this.availability,
    location: BookResourceLocation? = this.location,
): BookSourceResource = BookSourceResource(
    id = id,
    title = title,
    order = order,
    groupId = groupId,
    mediaType = mediaType,
    size = size,
    revision = revision,
    availability = availability,
    location = location,
)

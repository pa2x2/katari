package app.katari.sync.protocol.version

/**
 * The protocol is versioned as a whole by one integer. A server accepts a range of versions ([ProtocolVersionRange])
 * and refuses the others with [app.katari.sync.protocol.error.SyncErrorCode.PROTOCOL_VERSION_UNSUPPORTED].
 *
 * Messages evolve the protobuf way without a new version: a field added later takes an unused number and a Kotlin
 * default, so older peers skip it and newer peers read its absence as the default. Field numbers are never reused or
 * renumbered. The version goes up only when an older peer would get a message wrong: a field changes meaning, a new
 * field must not be ignored, or an enum gains an entry (kotlinx protobuf refuses enum numbers it does not know, so a
 * peer sends only the entries the other side's version has). It also goes up when apps rely on something only newer
 * servers do, as version 2's device messages ([app.katari.sync.protocol.message.DeviceMessage]) and version 3's
 * backups ([app.katari.sync.protocol.backup.AccountBackups]). Version 4 brought added subtitles' files
 * ([app.katari.sync.protocol.file.FileCategory.SUBTITLE]), version 5 added upscaling models' files
 * ([app.katari.sync.protocol.file.FileCategory.UPSCALER]), and version 6 uploads files in parts
 * ([app.katari.sync.protocol.http.SyncHttp.filePartsPath]) and brought the files of local titles
 * ([app.katari.sync.protocol.file.FileCategory.LOCAL_TITLE]).
 *
 * Record payloads are not covered: each kind versions its own format
 * ([app.katari.sync.protocol.record.RecordEnvelope.kindVersion]), and the server never needs to understand it.
 */
object SyncProtocolVersion {
    const val CURRENT: Int = 6
}

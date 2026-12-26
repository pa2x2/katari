package app.katari.sync.protocol.file

import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber

/**
 * A file named by its content, which is how records refer to files and how files are uploaded and downloaded. The
 * same file from two devices is the same reference, so the server stores it once.
 */
@Serializable
data class FileReference(
    @ProtoNumber(1) val category: FileCategory,
    /** SHA-256 of the file's bytes, as 64 lowercase hex digits; the server checks an upload against it. */
    @ProtoNumber(2) val sha256: String,
    /** In bytes. */
    @ProtoNumber(3) val size: Long,
)

/**
 * Where the server files a reference, since each category has a folder of its own. [since] is the protocol version
 * that brought the category: a peer on an older one can't read a reference to it.
 */
@Serializable
enum class FileCategory(val since: Int) {
    @ProtoNumber(1)
    COVER(since = 1),

    @ProtoNumber(2)
    FONT(since = 1),

    /** A subtitle added to an episode. */
    @ProtoNumber(3)
    SUBTITLE(since = 4),

    /** One file of an upscaling model the person added. */
    @ProtoNumber(4)
    UPSCALER(since = 5),

    /** A file of a title of a local source, or the cover taken out of one. */
    @ProtoNumber(5)
    LOCAL_TITLE(since = 6),
}

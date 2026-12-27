package app.katari.sync.records.localtitle

import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.records.payload.Stamped
import app.katari.sync.records.payload.SyncedFile
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoIntegerType
import kotlinx.serialization.protobuf.ProtoNumber
import kotlinx.serialization.protobuf.ProtoType

/**
 * A title of the local source the account keeps, whose files are records of their own ([LocalFilePayload]). What is
 * taken out of the files stands here, so a device shows the title without having any of them.
 */
@Serializable
data class LocalTitlePayload(
    /** As `entries.type` stores it. */
    @ProtoNumber(1) val type: String,
    /** The name of the title's folder. */
    @ProtoNumber(2) val folder: String,
    /** The cover taken out of the first chapter; null where the title's files have one of their own, or none. */
    @ProtoNumber(3) val cover: Stamped<SyncedFile?>,
    /** What the files say about the title inside, as [app.katari.localtitle.details.LocalTitleDetails] in JSON. */
    @ProtoNumber(4) val inside: Stamped<String?>,
    /**
     * Set as the title is deleted, for the tombstone to hold: the devices that also delete the files the person put
     * there, rather than only what was downloaded. They are those the person was told of, which leaves out one that has
     * such files and hadn't said so yet.
     */
    @ProtoNumber(5) @ProtoType(ProtoIntegerType.FIXED) val deletesOwnFilesOn: List<DeviceId> = emptyList(),
)

/** One file in a title's folder, or the folder of pictures that is one of its chapters. */
@Serializable
data class LocalFilePayload(
    @ProtoNumber(1) val type: String,
    @ProtoNumber(2) val folder: String,
    /** Where it lies in the title's folder, with `/` between folders. */
    @ProtoNumber(3) val path: String,
    @ProtoNumber(4) val content: Stamped<LocalFileContent>,
)

@Serializable
data class LocalFileContent(
    /** Of a folder of pictures, the pack it travels as ([app.katari.localtitle.chapter.PictureFolder]). */
    @ProtoNumber(1) val file: SyncedFile,
    /** Epoch milliseconds, which date a chapter that names no date of its own. */
    @ProtoNumber(2) val modifiedAt: Long,
    @ProtoNumber(3) val isPictureFolder: Boolean = false,
    /** What a chapter says about itself inside, as [app.katari.localtitle.chapter.ChapterInside] in JSON. */
    @ProtoNumber(4) val inside: String? = null,
    /**
     * What the title's `details.json` holds, which is read before any file of the title is fetched; null as well for one
     * of more than [MAX_TEXT_BYTES].
     */
    @ProtoNumber(5) val text: String? = null,
    /** The device that is still sending the file; null once the server has it. */
    @ProtoNumber(6) @ProtoType(ProtoIntegerType.FIXED) val sender: DeviceId? = null,
) : Comparable<LocalFileContent> {
    // Two edits of a file never tie, and two files added at once are settled before they compare (LocalFileKind.merge)
    override fun compareTo(other: LocalFileContent): Int =
        compareValuesBy(this, other, LocalFileContent::file, { it.sender?.value }, LocalFileContent::modifiedAt)

    companion object {
        /** Room for thousands of chapters with a summary each. */
        const val MAX_TEXT_BYTES = 2 * 1024 * 1024
    }
}

package app.katari.sync.protocol.file

import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber

/** How much of a file uploaded in parts the server has. */
@Serializable
data class FileUploadProgress(
    /** In bytes from the file's start, where the next part starts; the file's whole size once the server has it. */
    @ProtoNumber(1) val received: Long = 0,
)

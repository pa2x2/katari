package app.katari.sync.records.library

import app.katari.sync.records.payload.Stamped
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber

/** A category a person made. */
@Serializable
data class CategoryPayload(
    @ProtoNumber(1) val profileUuid: String,
    @ProtoNumber(2) val name: Stamped<String>,
    @ProtoNumber(3) val order: Stamped<Long>,
    /** Per-category sort and display flags. */
    @ProtoNumber(4) val flags: Stamped<Long>,
)

package app.katari.sync.client.kind.statistics

import app.katari.sync.records.payload.Stamped
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber

/** The latest year recap edition a profile's person opened, such as `2026-so-far` or `2026`. */
@Serializable
data class YearRecapOpenedPayload(
    @ProtoNumber(1) val profileUuid: String,
    @ProtoNumber(2) val edition: Stamped<String>,
)

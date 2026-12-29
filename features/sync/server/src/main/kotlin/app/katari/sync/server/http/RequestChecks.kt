package app.katari.sync.server.http

import app.katari.sync.protocol.account.RedeemInviteRequest
import app.katari.sync.protocol.account.RedeemResetCodeRequest
import app.katari.sync.protocol.device.DeviceDescription
import app.katari.sync.protocol.device.LinkCodeAccountRequest
import app.katari.sync.protocol.device.RegisterDeviceRequest
import app.katari.sync.protocol.file.FileReference
import app.katari.sync.protocol.message.FetchMessagesRequest
import app.katari.sync.protocol.message.MessageLimits
import app.katari.sync.protocol.message.SendMessageRequest
import app.katari.sync.protocol.pull.GroupRequest
import app.katari.sync.protocol.pull.KindsRequest
import app.katari.sync.protocol.pull.PullRequest
import app.katari.sync.protocol.push.PushRequest
import app.katari.sync.protocol.record.RecordEnvelope
import io.ktor.server.plugins.BadRequestException

/**
 * The shape rules of requests, checked before they reach the services, which take them as well formed. Limits keep
 * one device from storing unbounded keys or names; payload sizes are bounded by the request size instead.
 */
internal object RequestChecks {
    private const val MAX_KEY_LENGTH = 512
    private const val MAX_KIND_LENGTH = 128
    private const val MAX_KINDS = 100
    private const val MAX_CHANGE_ID_LENGTH = 128
    private const val MAX_CODE_LENGTH = 64
    private val sha256Hex = Regex("[0-9a-f]{64}")

    fun check(request: RegisterDeviceRequest) {
        require((request.password == null) != (request.linkCode == null)) {
            "Exactly one of a password and a link code"
        }
        check(request.device)
    }

    fun check(request: LinkCodeAccountRequest) {
        require(request.code.length <= MAX_CODE_LENGTH) { "Code length" }
    }

    fun check(request: RedeemInviteRequest) {
        require(request.code.length <= MAX_CODE_LENGTH) { "Invite code length" }
        check(request.device)
    }

    fun check(request: RedeemResetCodeRequest) {
        require(request.code.length <= MAX_CODE_LENGTH) { "Reset code length" }
        check(request.device)
    }

    fun check(request: PushRequest) {
        request.records.forEach(::check)
    }

    fun check(request: PullRequest) {
        require(request.after >= 0 && request.limit >= 0) { "Negative position or limit" }
        request.syncedUpTo?.let { require(it in 0..request.after) { "Synced position past the pull's" } }
        request.device?.let(::check)
    }

    fun check(request: GroupRequest) {
        require(request.group.length in 1..MAX_KEY_LENGTH) { "Group length" }
        require(request.after >= 0) { "Negative position" }
    }

    fun check(request: KindsRequest) {
        require(request.kinds.size in 1..MAX_KINDS) { "Number of kinds" }
        request.kinds.forEach { require(it.length in 1..MAX_KIND_LENGTH) { "Kind length" } }
        require(request.after >= 0) { "Negative position" }
    }

    fun check(request: SendMessageRequest) {
        require(request.body.kind.length in 1..MessageLimits.MAX_KIND_LENGTH) { "Message kind length" }
        require(request.body.payload.size <= MessageLimits.MAX_PAYLOAD_BYTES) { "Message payload size" }
        require(request.lifetimeMillis in 1..MessageLimits.MAX_LIFETIME.inWholeMilliseconds) { "Message lifetime" }
        require(request.replaces.length <= MessageLimits.MAX_REPLACES_LENGTH) { "Message replaces length" }
    }

    fun check(request: FetchMessagesRequest) {
        require(request.after >= 0) { "Negative message number" }
        require(request.waitMillis in 0..FetchMessagesRequest.MAX_WAIT_MILLIS) { "Message wait" }
    }

    fun isSha256(text: String): Boolean = sha256Hex.matches(text)

    fun check(file: FileReference) {
        require(isSha256(file.sha256) && file.size >= 0) { "Malformed file reference" }
    }

    private fun check(record: RecordEnvelope) {
        require(record.key.length in 1..MAX_KEY_LENGTH) { "Record key length" }
        require(record.kind.length in 1..MAX_KIND_LENGTH) { "Record kind length" }
        require(record.changeId.length in 1..MAX_CHANGE_ID_LENGTH) { "Change id length" }
        require(record.basedOn >= 0) { "Negative based-on sequence" }
        require(record.group.length <= MAX_KEY_LENGTH) { "Group length" }
        record.files.forEach(::check)
    }

    private fun check(description: DeviceDescription) {
        listOf(description.name, description.platform, description.appVersion).forEach {
            require(it.isNotBlank() && it.length <= DeviceDescription.MAX_FIELD_LENGTH) {
                "Device description field length"
            }
        }
        require(description.messageKinds.size <= DeviceDescription.MAX_MESSAGE_KINDS) { "Message kinds count" }
        description.messageKinds.forEach { kind ->
            require(kind.length in 1..MessageLimits.MAX_KIND_LENGTH && kind.none { it == '\n' || it == '\r' }) {
                "Message kind"
            }
        }
    }

    private inline fun require(condition: Boolean, message: () -> String) {
        if (!condition) throw BadRequestException(message())
    }
}

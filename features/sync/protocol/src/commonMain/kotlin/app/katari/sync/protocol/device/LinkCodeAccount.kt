package app.katari.sync.protocol.device

import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber

/**
 * Asks what a one-time code a person typed or scanned is, so a new device can say what it joins before it does
 * (D027): a linked device's link code, or, when [alsoInvites] and [alsoResetCodes] say the app takes them in the same
 * place, an invite or a password's reset code.
 * Looking a code up doesn't use it, and counts toward the same guessing limit as using it; a code that is wrong,
 * expired or used gets the same refusal.
 */
@Serializable
data class LinkCodeAccountRequest(
    /** As the person typed it; case, dashes and spaces don't matter. */
    @ProtoNumber(1) val code: String,
    /**
     * Whether the app takes an invite's code where it takes a link code. A server from before this field ignores it
     * and refuses invites here as unknown codes.
     */
    @ProtoNumber(2) val alsoInvites: Boolean = false,
    /** As [alsoInvites], for a password's reset code. */
    @ProtoNumber(3) val alsoResetCodes: Boolean = false,
)

/** What a looked-up code is. A server from before [LinkCodeAccount.kind] knows only link codes, the default. */
@Serializable
enum class OneTimeCodeKind {
    @ProtoNumber(1)
    LINK_CODE,

    /** An invite from the server's web page: it creates a new account, so it has no [LinkCodeAccount.accountName]. */
    @ProtoNumber(2)
    INVITE,

    /** A reset code from the server's web page: it sets a new password for [LinkCodeAccount.accountName]. */
    @ProtoNumber(3)
    RESET_CODE,
}

/**
 * What a code joins: for a link code or a reset code, the account by the name it signs in with, and the name of the device that shows
 * the code, as a scanned code names it; [fromDevice] is null from a server that doesn't keep it, or when that device
 * has left.
 */
@Serializable
data class LinkCodeAccount(
    /** Null only for an [OneTimeCodeKind.INVITE], which no account has yet. */
    @ProtoNumber(1) val accountName: String? = null,
    @ProtoNumber(2) val fromDevice: String? = null,
    @ProtoNumber(3) val kind: OneTimeCodeKind = OneTimeCodeKind.LINK_CODE,
    /** The link code came from the account's web page rather than a device; false from a server before this field. */
    @ProtoNumber(4) val fromWebPage: Boolean = false,
)

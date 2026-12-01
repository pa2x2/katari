package app.katari.codesignin

import kotlin.time.Duration

/**
 * The code the person enters on [pageUrl] to let the app in. [expiresAt] is in epoch milliseconds. [deviceCode] is
 * what the app shows the service while it waits, never the person.
 */
class SignInCode(
    val userCode: String,
    val pageUrl: String,
    val expiresAt: Long,
    internal val deviceCode: String,
    internal val interval: Duration,
)

/** What the person allowed: a [refreshToken] that lasts until they take it back, and an [access] token to use now. */
class SignInGrant(val refreshToken: String, val access: AccessToken)

/** A short-lived token for the service's API; [expiresAt] is in epoch milliseconds. */
class AccessToken(val value: String, val expiresAt: Long)

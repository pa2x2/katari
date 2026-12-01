package app.katari.codesignin

/**
 * Why a sign-in or a refresh ended without tokens. A service that can't be reached is a plain [java.io.IOException]
 * instead, since trying again later may work.
 */
sealed class CodeSignInFailure(message: String) : Exception(message) {
    /** The person turned the app down on the service's page. */
    class Declined : CodeSignInFailure("Access wasn't allowed")

    /** The code ran out before the person entered it. */
    class Expired : CodeSignInFailure("The code expired")

    /** The service no longer takes the refresh token: the person took the app's access back, or it lapsed. */
    class Revoked : CodeSignInFailure("Access was taken back")

    /** Any other answer the service gave, named by its [error] code. */
    class Refused(val error: String) : CodeSignInFailure("The sign-in was refused: $error")
}

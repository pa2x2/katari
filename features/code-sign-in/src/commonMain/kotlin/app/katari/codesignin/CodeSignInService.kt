package app.katari.codesignin

import okhttp3.HttpUrl

/**
 * An account service a person signs in to with a code: where the app asks for a code ([codeUrl]), trades it for
 * tokens and refreshes them ([tokenUrl]), and gives them back ([revokeUrl]). [clientSecret] ships in the app, as every
 * installed app's does, so it identifies the app rather than proving it.
 */
class CodeSignInService(
    val codeUrl: HttpUrl,
    val tokenUrl: HttpUrl,
    val revokeUrl: HttpUrl,
    val clientId: String,
    val clientSecret: String,
    val scopes: List<String>,
)

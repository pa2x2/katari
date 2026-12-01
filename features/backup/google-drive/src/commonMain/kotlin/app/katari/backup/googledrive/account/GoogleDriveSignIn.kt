package app.katari.backup.googledrive.account

import app.katari.codesignin.CodeSignInService
import okhttp3.HttpUrl.Companion.toHttpUrl

/**
 * Katari's OAuth client in its Google Cloud project (katari-8c97d), of the "TVs and Limited Input devices" kind, which
 * is the kind Google lets sign in with a code. Google turns down drive.appdata for this kind of client, so backups live
 * in a folder of the person's Drive.
 */
internal val GoogleDriveSignIn = CodeSignInService(
    codeUrl = "https://oauth2.googleapis.com/device/code".toHttpUrl(),
    tokenUrl = "https://oauth2.googleapis.com/token".toHttpUrl(),
    revokeUrl = "https://oauth2.googleapis.com/revoke".toHttpUrl(),
    clientId = "307925571750-v3gihql5i9hobnknq4mo2ri2p9bf99o8.apps.googleusercontent.com",
    clientSecret = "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",
    scopes = listOf("https://www.googleapis.com/auth/drive.file"),
)

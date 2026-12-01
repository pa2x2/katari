package app.katari.backup.googledrive.host

import app.katari.backup.googledrive.account.GoogleDriveTokens
import app.katari.translation.provider.server.SecretStore
import app.katari.translation.provider.server.ServerConnectionId
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject

/** The Google Drive sign-in in the platform's store for secrets, as the sync device token is. */
@Inject
@ContributesBinding(AppScope::class)
class SecretStoreGoogleDriveTokens(private val secrets: SecretStore) : GoogleDriveTokens {
    override val isAvailable: Boolean get() = secrets.isAvailable

    override fun read(): String? = secrets.read(TOKEN)

    // The store forgets a key when given a blank one.
    override fun write(token: String?) = secrets.write(TOKEN, token.orEmpty())

    private companion object {
        val TOKEN = ServerConnectionId(
            preferencesName = "google-drive.sign-in",
            apiKeyAlias = "katari_google_drive_sign_in",
            apiKeyLabel = "Katari Google Drive sign-in",
        )
    }
}

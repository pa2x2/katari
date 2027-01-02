package app.katari.translation.provider.server

import android.content.Context
import tachiyomi.i18n.*
import java.util.concurrent.ConcurrentHashMap

/**
 * Keeps each connection's API key encrypted under the Android Keystore key named by its
 * [ServerConnectionId.apiKeyAlias], as ciphertext in the connection's own preferences file.
 */
internal class AndroidKeystoreSecretStore(private val context: Context) : SecretStore {
    private val stores = ConcurrentHashMap<String, AndroidKeystoreApiKeyStore>()

    override val isAvailable: Boolean = true

    override val texts = SecretStoreTexts(
        serverKeyNote = MR.strings.server_connection_security_description,
        passwordNote = PlatformStrings.subtitle_account_password_note,
        unavailableNote = null,
        syncSignInUnreadable = PlatformStrings.sync_status_token_unreadable,
        syncSignInUnreadableHelp = PlatformStrings.sync_token_unreadable_help,
        readAgain = PlatformStrings.sync_action_read_sign_in_again,
    )

    override fun read(connection: ServerConnectionId): String? = store(connection).read()

    override fun allowAsking(connection: ServerConnectionId) = store(connection).allowAsking()

    override fun write(connection: ServerConnectionId, value: String) = store(connection).write(value)

    private fun store(connection: ServerConnectionId): AndroidKeystoreApiKeyStore =
        stores.getOrPut(connection.apiKeyAlias) {
            AndroidKeystoreApiKeyStore(
                preferences = context.getSharedPreferences(connection.preferencesName, Context.MODE_PRIVATE),
                keyAlias = connection.apiKeyAlias,
            )
        }
}

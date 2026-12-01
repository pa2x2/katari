package app.katari.sync.ui.page

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalUriHandler
import app.katari.sync.protocol.http.SyncHttp
import okhttp3.HttpUrl

/** Opens the account's page on [server]'s web page in the browser, where the person signs in. */
@Composable
internal fun rememberOpenAccountPage(server: HttpUrl): () -> Unit {
    val uriHandler = LocalUriHandler.current
    return { uriHandler.openUri(server.resolve(SyncHttp.ACCOUNT_PAGE.removePrefix("/")).toString()) }
}

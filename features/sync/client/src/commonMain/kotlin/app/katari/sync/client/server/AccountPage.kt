package app.katari.sync.client.server

import app.katari.sync.protocol.http.SyncHttp
import okhttp3.HttpUrl

/** The account's page on the server's web pages, where the person signs in to manage the account and its backups. */
val HttpUrl.accountPage: HttpUrl get() = checkNotNull(resolve(SyncHttp.ACCOUNT_PAGE.removePrefix("/")))

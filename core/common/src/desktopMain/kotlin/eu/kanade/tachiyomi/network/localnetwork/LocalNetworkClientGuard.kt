package eu.kanade.tachiyomi.network.localnetwork

import android.content.Context
import okhttp3.OkHttpClient

/** Kept for extensions that put the guard on their own clients; desktops ask no permission for the local network. */
fun OkHttpClient.guardingLocalNetworkAccess(context: Context, deniedMessage: (host: String) -> String): OkHttpClient =
    this

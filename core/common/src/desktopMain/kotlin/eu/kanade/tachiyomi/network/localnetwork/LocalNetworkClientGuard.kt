package eu.kanade.tachiyomi.network.localnetwork

import android.content.Context
import app.katari.core.common.network.localnetwork.NoLocalNetworkPermission
import okhttp3.OkHttpClient

/** Kept as Android has it, for extensions that put the guard on their own clients. */
fun OkHttpClient.guardingLocalNetworkAccess(context: Context, deniedMessage: (host: String) -> String): OkHttpClient =
    guardedBy(NoLocalNetworkPermission, deniedMessage)

package eu.kanade.tachiyomi.network.localnetwork

import android.content.Context
import app.katari.core.common.network.localnetwork.AndroidLocalNetworkPermission
import okhttp3.OkHttpClient

fun OkHttpClient.guardingLocalNetworkAccess(context: Context, deniedMessage: (host: String) -> String): OkHttpClient =
    guardedBy(AndroidLocalNetworkPermission(context.applicationContext), deniedMessage)

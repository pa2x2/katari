package app.katari.translation.provider.server

import app.katari.core.common.network.isPrivateInTransit
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Accepts only server endpoints that keep text and keys private in transit ([isPrivateInTransit]).
 * Endpoints may carry no credentials, query, or fragment, and are normalized to end with a slash.
 */
object ServerEndpointPolicy {
    fun validate(value: String): HttpUrl? {
        val endpoint = value.trim().toHttpUrlOrNull() ?: return null
        if (endpoint.username.isNotEmpty() || endpoint.password.isNotEmpty()) return null
        if (endpoint.query != null || endpoint.fragment != null) return null
        if (!endpoint.isPrivateInTransit) return null
        return endpoint.newBuilder()
            .encodedPath(endpoint.encodedPath.trimEnd('/') + "/")
            .build()
    }
}

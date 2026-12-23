package app.katari.telemetry

import com.posthog.kmp.PostHog
import com.posthog.kmp.PostHogBeforeSend
import com.posthog.kmp.PostHogConfig
import com.posthog.kmp.PostHogContext
import kotlinx.coroutines.CoroutineScope

internal actual object PostHogClient {
    actual fun setUp(
        token: String,
        host: TelemetryHost,
        addedProperties: (event: String, activity: String?) -> Map<String, Any>?,
        onActivityResumed: (name: String) -> Unit,
        scope: CoroutineScope,
    ) {
        val session = LinuxSession.read().properties
        val beforeSend = PostHogBeforeSend { event ->
            addedProperties(event.event, null)?.let { added ->
                event.copy { properties = added + session + properties }
            }
        }
        val config = PostHogConfig(token) {
            this.host = PostHogProject.HOST
            preloadFeatureFlags = false
            this.beforeSend = listOf(beforeSend)
            errorTracking { autoCapture = true }
        }
        PostHog.setup(config, PostHogContext())
        // PostHog keeps an opt-out from an earlier run, while the user's switches are what decide
        if (PostHog.isOptedOut()) PostHog.optIn()
        PostHog.register(APP_VERSION, host.appVersion)
    }

    actual fun optIn() {
        PostHog.optIn()
    }

    actual fun optOut() {
        PostHog.optOut()
    }

    actual fun capture(event: String, properties: Map<String, Any>) {
        PostHog.capture(event, properties)
    }

    actual fun captureException(throwable: Throwable) {
        PostHog.captureException(throwable)
    }
}

private const val APP_VERSION = "\$app_version"

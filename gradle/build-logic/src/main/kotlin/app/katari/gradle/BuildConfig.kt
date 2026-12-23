package app.katari.gradle

import org.gradle.api.GradleException
import org.gradle.api.Project

interface BuildConfig {
    val includeTelemetry: Boolean

    /**
     * The token of Katari's PostHog project, which only the release workflow passes. A build that carries telemetry but
     * no token sends nothing.
     */
    val postHogProjectToken: String?

    /**
     * The Firebase app that tells Katari of new releases, which only the release workflow passes. A release build
     * without it hears of them when it checks for updates.
     */
    val firebaseApp: FirebaseApp?

    val includeDependencyInfo: Boolean

    /** Whether the desktop app is built as the release, rather than as the development build every other build is. */
    val desktopRelease: Boolean
}

class FirebaseApp(val apiKey: String, val appId: String, val projectId: String)

val Project.Config: BuildConfig get() = object : BuildConfig {
    override val includeTelemetry: Boolean = providers.gradleProperty("include-telemetry").isPresent
    override val postHogProjectToken: String? = providers.gradleProperty("posthog-project-token").orNull
    override val firebaseApp: FirebaseApp? = firebaseApp()
    override val includeDependencyInfo: Boolean = providers.gradleProperty("include-dependency-info").isPresent
    override val desktopRelease: Boolean = providers.gradleProperty("desktop-release").isPresent
}

/** Fails when only some of the values are given, or an empty one, as an unset GitHub secret is. */
private fun Project.firebaseApp(): FirebaseApp? {
    val names = listOf("firebase-api-key", "firebase-app-id", "firebase-project-id")
    val values = names.map { providers.gradleProperty(it).orNull }
    if (values.all { it == null }) return null
    val missing = names.filterIndexed { index, _ -> values[index].isNullOrBlank() }
    if (missing.isNotEmpty()) throw GradleException("No value for ${missing.joinToString { "-P$it" }}")
    val (apiKey, appId, projectId) = values.filterNotNull()
    return FirebaseApp(apiKey, appId, projectId)
}

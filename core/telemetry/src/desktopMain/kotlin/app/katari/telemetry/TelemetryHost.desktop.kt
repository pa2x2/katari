package app.katari.telemetry

/**
 * [appVersion] is the desktop app's own version, which nothing on the JVM reports for it, and [systemProperties] what
 * the operating system adds to every event.
 */
actual class TelemetryHost(val appVersion: String, val systemProperties: Map<String, String>)

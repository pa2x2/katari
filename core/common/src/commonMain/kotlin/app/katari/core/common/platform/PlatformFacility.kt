package app.katari.core.common.platform

/**
 * Marks a contract each platform answers itself: an operating-system or platform service, a viewer or player until the
 * platform has one, or a fact of the platform's, such as its build. Everything else a platform binds is the shared
 * implementation, which answers from these, so the facilities are what supporting a new platform takes.
 *
 * `checkPlatformFacilities` holds both sides to it: a platform implements and binds only facilities and types of its
 * own, and no shared binding binds a facility. So a graph that leaves out a platform's answer fails to compile rather
 * than falling back to a shared one. Where several platforms would answer alike, the class is shared and each of them
 * binds it. A platform without the service binds a stand-in that reports it as not offered through the contract's own
 * members. A facility names no type that only a JVM has, such as `java.io.File`, so that a platform without one can
 * implement it.
 *
 * Kept to the sources, so the extension SDK classes it marks compile as they did.
 */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.SOURCE)
annotation class PlatformFacility

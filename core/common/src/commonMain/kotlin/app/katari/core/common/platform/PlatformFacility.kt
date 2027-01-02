package app.katari.core.common.platform

/**
 * Marks a contract each platform answers itself: an operating-system or platform service, a viewer or player until the
 * platform has one, or a fact of the platform's, such as its build. Everything else a platform binds is the shared
 * implementation, which answers from these, so the facilities are what supporting a new platform takes.
 *
 * `checkPlatformFacilities` holds both sides to it: a platform implements and binds only facilities and types of its
 * own, and no shared binding binds a facility. So a graph that leaves out a platform's answer fails to compile rather
 * than falling back to a shared one. Where several platforms would answer alike, the class is shared and each of them
 * binds it. A facility names no type that only a JVM has, such as `java.io.File`, so that a platform without one can
 * implement it.
 *
 * What only some platforms have at all is an [OptionalPlatformFacility] instead.
 *
 * Kept to the sources, so the extension SDK classes it marks compile as they did.
 */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.SOURCE)
annotation class PlatformFacility

/**
 * Marks a contract for what only some platforms have, such as a share sheet: a [PlatformFacility] that a platform
 * without it leaves unbound, rather than answering with a class that does nothing. What the app offers through it is
 * then hidden.
 *
 * A platform that has it binds it as nullable, `val AndroidShareSheet.shareSheet: ShareSheet?`, or as null where it
 * only finds out at run time that it hasn't. Shared code asks for the nullable type with a default of null: a parameter
 * as `shareSheet: ShareSheet? = null`, and a graph as
 * `@OptionalBinding val shareSheet: ShareSheet? get() = null`. Metro takes `ShareSheet` and `ShareSheet?` for two
 * bindings, so one bound without the question mark would silently go unused; `checkPlatformFacilities` reports that, and
 * a contract no platform binds.
 */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.SOURCE)
annotation class OptionalPlatformFacility

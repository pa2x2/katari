package app.katari.desktop.linux.process

import com.sun.jna.Library
import com.sun.jna.Native

/**
 * Sets the C library's number format back to C's for the whole process, as setting it is not thread-safe.
 *
 * The Java launcher takes every locale category from the environment, but native libraries read and write numbers
 * through the C library, and libmpv refuses to start unless numbers have a decimal point. The JVM formats its own
 * numbers, so nothing in the process needs the user's format.
 */
internal fun useCNumberFormat() {
    val _ = LocaleLibrary.INSTANCE.setlocale(LC_NUMERIC, "C")
}

private interface LocaleLibrary : Library {
    fun setlocale(category: Int, locale: String?): String?

    companion object {
        val INSTANCE: LocaleLibrary = Native.load("c", LocaleLibrary::class.java)
    }
}

private const val LC_NUMERIC = 1

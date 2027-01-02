package app.katari.core.common.nativelibrary

import com.sun.jna.Library
import com.sun.jna.Native
import java.io.IOException

/**
 * Loads the C library [name], as the linker knows it, as [type]: the copy the app carries for the system it runs on,
 * where JNA looks for one in the resources, or else the one installed on the system, whose file JNA finds under the
 * name and version the system gives it.
 */
fun <T : Library> loadNativeLibrary(name: String, type: Class<T>, options: Map<String, Any>): Result<T> {
    val carriedFailure = try {
        val carried = Native.extractFromResourcePath(name, type.classLoader)
        return Result.success(Native.load(carried.absolutePath, type, options))
    } catch (e: IOException) {
        e
    } catch (e: UnsatisfiedLinkError) {
        e
    }
    return try {
        Result.success(Native.load(name, type, options))
    } catch (e: UnsatisfiedLinkError) {
        e.addSuppressed(carriedFailure)
        Result.failure(e)
    }
}

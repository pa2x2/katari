package app.katari.extension.runtime.jvm.conversion

import org.objectweb.asm.Opcodes
import org.objectweb.asm.commons.Remapper

/**
 * Points an extension's uses of what Android builds on ICU at the ICU the stand-ins ship.
 *
 * `android.icu` is ICU4J itself under another name, so all of it is redirected.
 *
 * `java.text.SimpleDateFormat` becomes the stand-ins' ICU-backed one, which parses and formats dates as Android's
 * ICU-based class does: the JDK's differs in month and weekday names, era and time-zone text for many locales, so a
 * source's date patterns would parse nothing. No other class of `java.text` is redirected, as in Suwayomi. The
 * stand-ins' `Calendar`, `TimeZone` and `NumberFormat` take and return ICU types where the JDK's take its own, so a call
 * redirected to them would find no such method.
 */
internal object IcuRedirect : Remapper(Opcodes.ASM9) {
    override fun map(internalName: String): String = when {
        internalName.startsWith(ANDROID_ICU) -> ICU4J + internalName.removePrefix(ANDROID_ICU)
        internalName == "java/text/SimpleDateFormat" -> "xyz/nulldev/androidcompat/replace/java/text/SimpleDateFormat"
        else -> internalName
    }

    private const val ANDROID_ICU = "android/icu/"
    private const val ICU4J = "com/ibm/icu/"
}

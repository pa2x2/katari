package tachiyomi.i18n.text

import dev.icerock.moko.resources.StringResource
import dev.icerock.moko.resources.desc.StringDesc
import tachiyomi.i18n.locale.formatLocale

/** [resource] filled with [args], for a text that is put into words later. Used instead of `ResourceFormatted`. */
expect class FilledText(resource: StringResource, vararg args: Any) : StringDesc

/** [this] with [args] in its placeholders: numbers as the app writes them, and texts each kept in one piece. */
internal fun String.filledWith(args: List<Any>): String =
    String.format(formatLocale(), this, *args.map { if (it is String) it.setApart() else it }.toTypedArray())

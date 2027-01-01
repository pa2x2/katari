package tachiyomi.i18n.text

import android.content.Context
import dev.icerock.moko.resources.StringResource
import dev.icerock.moko.resources.desc.Resource
import dev.icerock.moko.resources.desc.StringDesc

actual class FilledText actual constructor(
    private val resource: StringResource,
    private vararg val args: Any,
) : StringDesc {
    override fun toString(context: Context): String =
        StringDesc.Resource(resource).toString(context).filledWith(args.inWords(context))
}

internal fun Array<out Any>.inWords(context: Context): List<Any> =
    map { if (it is StringDesc) it.toString(context) else it }

package tachiyomi.i18n.text

import dev.icerock.moko.resources.StringResource
import dev.icerock.moko.resources.desc.Resource
import dev.icerock.moko.resources.desc.StringDesc

actual class FilledText actual constructor(
    private val resource: StringResource,
    private vararg val args: Any,
) : StringDesc {
    override fun localized(): String = StringDesc.Resource(resource).localized().filledWith(args.inWords())
}

internal fun Array<out Any>.inWords(): List<Any> = map { if (it is StringDesc) it.localized() else it }

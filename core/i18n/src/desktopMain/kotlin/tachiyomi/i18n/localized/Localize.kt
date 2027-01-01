package tachiyomi.i18n.localized

import dev.icerock.moko.resources.PluralsResource
import dev.icerock.moko.resources.StringResource
import dev.icerock.moko.resources.desc.Plural
import dev.icerock.moko.resources.desc.Resource
import dev.icerock.moko.resources.desc.StringDesc
import tachiyomi.i18n.text.FilledText
import tachiyomi.i18n.text.asAppText
import tachiyomi.i18n.text.filledWith
import tachiyomi.i18n.text.inWords

// The desktop counterparts of tachiyomi.i18n.context, in the JVM's default locale

fun stringResource(resource: StringResource): String {
    return StringDesc.Resource(resource).localized().asAppText()
}

fun stringResource(resource: StringResource, vararg args: Any): String {
    return FilledText(resource, *args).localized().asAppText()
}

fun stringResource(text: StringDesc): String {
    return text.localized().asAppText()
}

fun pluralStringResource(resource: PluralsResource, count: Int): String {
    return StringDesc.Plural(resource, count).localized().asAppText()
}

fun pluralStringResource(resource: PluralsResource, count: Int, vararg args: Any): String {
    return StringDesc.Plural(resource, count).localized().filledWith(args.inWords()).asAppText()
}

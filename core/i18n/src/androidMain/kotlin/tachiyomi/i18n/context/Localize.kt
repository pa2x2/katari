package tachiyomi.i18n.context

import android.content.Context
import dev.icerock.moko.resources.PluralsResource
import dev.icerock.moko.resources.StringResource
import dev.icerock.moko.resources.desc.Plural
import dev.icerock.moko.resources.desc.Resource
import dev.icerock.moko.resources.desc.StringDesc
import tachiyomi.i18n.text.FilledText
import tachiyomi.i18n.text.asAppText
import tachiyomi.i18n.text.filledWith
import tachiyomi.i18n.text.inWords

fun Context.stringResource(resource: StringResource): String {
    return StringDesc.Resource(resource).toString(this).asAppText()
}

fun Context.stringResource(resource: StringResource, vararg args: Any): String {
    return FilledText(resource, *args).toString(this).asAppText()
}

fun Context.stringResource(text: StringDesc): String {
    return text.toString(this).asAppText()
}

fun Context.pluralStringResource(resource: PluralsResource, count: Int): String {
    return StringDesc.Plural(resource, count).toString(this).asAppText()
}

fun Context.pluralStringResource(resource: PluralsResource, count: Int, vararg args: Any): String {
    return StringDesc.Plural(resource, count).toString(this).filledWith(args.inWords(this)).asAppText()
}

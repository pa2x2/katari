package eu.kanade.presentation.browse.components

import androidx.compose.runtime.Composable
import eu.kanade.tachiyomi.extension.kind.LibVersionRange
import eu.kanade.tachiyomi.extension.kind.UnsupportedSdk
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToNames
import tachiyomi.presentation.core.i18n.stringResource

/** Which library version the extension was built with and which ones this app loads instead. */
@Composable
internal fun unsupportedSdkMessage(extensionName: String, sdk: UnsupportedSdk): String {
    return stringResource(
        MR.strings.ext_unsupported_sdk_message,
        extensionName,
        sdk.family.library,
        sdk.libVersionName,
        stringResource(sdk.family.title),
        sdk.family.libVersionRanges.map { libVersionRangeText(it) }.joinToNames(),
    )
}

@Composable
internal fun libVersionRangeText(range: LibVersionRange): String {
    return if (range.isUnnamedPreRelease) {
        stringResource(MR.strings.name_with_note, range.text, stringResource(MR.strings.ext_library_pre_release))
    } else {
        range.text
    }
}

/**
 * What would let it load: a newer app for a newer library, or else an update of an [installed] extension. A store's
 * listing of an older one has nothing to update to.
 */
@Composable
internal fun unsupportedSdkAdvice(sdk: UnsupportedSdk, installed: Boolean): String? {
    return when {
        sdk.isNewer == true -> stringResource(MR.strings.ext_unsupported_sdk_update_app)
        sdk.isNewer == false && installed -> stringResource(MR.strings.ext_unsupported_sdk_update_extension)
        else -> null
    }
}

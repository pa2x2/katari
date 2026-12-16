package app.katari.entry.interactions.child

import app.katari.core.platform.PlatformContext
import tachiyomi.i18n.platform.stringResource

fun EntryChildProgressLabel.resolve(context: PlatformContext): String = when (this) {
    is EntryChildProgressLabel.Text -> value
    is EntryChildProgressLabel.Resource -> context.stringResource(resource, *args.toTypedArray())
}

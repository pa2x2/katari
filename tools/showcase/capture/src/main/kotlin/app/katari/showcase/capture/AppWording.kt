package app.katari.showcase.capture

import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import dev.icerock.moko.resources.PluralsResource
import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.context.pluralStringResource
import tachiyomi.i18n.context.stringResource

// The strings are packaged into this APK too, in the version the app was built with.
private val context get() = InstrumentationRegistry.getInstrumentation().context

/**
 * What the app shows for [resource]. Scenes name the strings of the controls they look for by key instead of spelling
 * them out: rewording one then changes nothing for a scene, and removing one stops the scene that looks for it from
 * compiling. Only what the app doesn't word itself is spelled out: titles and other content, engine names, and the
 * system's own screens.
 *
 * A key must be the one the control itself uses, not another string that happens to read the same.
 */
internal fun wording(resource: StringResource): String = context.stringResource(resource)

internal fun wording(resource: StringResource, vararg args: Any): String = context.stringResource(resource, *args)

internal fun wording(resource: PluralsResource, count: Int): String =
    context.pluralStringResource(resource, count, count)

internal fun byText(resource: StringResource): BySelector = By.text(wording(resource))

internal fun byText(resource: StringResource, vararg args: Any): BySelector = By.text(wording(resource, *args))

/** What shows no text but is named [resource] to a screen reader, as an icon button is. */
internal fun byDescription(resource: StringResource): BySelector = By.desc(wording(resource))

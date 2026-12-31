package tachiyomi.presentation.core.i18n

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import dev.icerock.moko.resources.PluralsResource
import dev.icerock.moko.resources.StringResource
import dev.icerock.moko.resources.desc.StringDesc

@Composable
@ReadOnlyComposable
expect fun stringResource(resource: StringResource): String

@Composable
@ReadOnlyComposable
expect fun stringResource(resource: StringResource, vararg args: Any): String

/** The words of [text], which is either a string of the app or a name nobody translates, such as one a user gave. */
@Composable
@ReadOnlyComposable
expect fun stringResource(text: StringDesc): String

@Composable
@ReadOnlyComposable
expect fun pluralStringResource(resource: PluralsResource, count: Int): String

@Composable
@ReadOnlyComposable
expect fun pluralStringResource(resource: PluralsResource, count: Int, vararg args: Any): String

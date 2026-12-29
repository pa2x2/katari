package app.katari.presentation.kit.layout

import androidx.compose.runtime.Composable
import dev.icerock.moko.resources.StringResource
import tachiyomi.domain.library.model.CoverSize
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

val CoverSize.labelRes: StringResource
    get() = when (this) {
        CoverSize.ExtraSmall -> MR.strings.pref_library_cover_size_extra_small
        CoverSize.Small -> MR.strings.size_small
        CoverSize.Medium -> MR.strings.size_medium
        CoverSize.Large -> MR.strings.size_large
        CoverSize.ExtraLarge -> MR.strings.size_extra_large
    }

/** The size, and how many covers fit per row once a grid has laid them out at it. */
@Composable
fun CoverSizing.label(): String {
    val label = stringResource(size.labelRes)
    return if (columns == 0) label else pluralStringResource(MR.plurals.cover_size_per_row, columns, label, columns)
}

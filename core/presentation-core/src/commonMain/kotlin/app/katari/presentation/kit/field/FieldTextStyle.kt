package app.katari.presentation.kit.field

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import app.katari.presentation.kit.content.alignedInLayout

/**
 * What is typed in a field, as large as the hint it replaces and the units beside it. Material's fields take the text
 * style around them unless they are given one, and in the kit that is a small one.
 */
@Composable
internal fun fieldTextStyle(): TextStyle = MaterialTheme.typography.bodyLarge.alignedInLayout()

package app.katari.presentation.kit.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/*
 * The type scale of a story page's sentences, notes and small labels. Pages are drawn at a fixed size with a font scale
 * of 1, so these sizes are exact on the shared image. The page's figures, names and headings are StoryLetters.
 */
internal fun storyTypography(base: Typography): Typography = base.copy(
    // Calendar day numbers: titleSmall marks the days of a run, bodyLarge every other day.
    titleSmall = TextStyle(fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, lineHeight = 18.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 18.sp),
    bodyMedium = TextStyle(fontSize = 16.sp, lineHeight = 23.sp),
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 17.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 13.sp),
)

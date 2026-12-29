package tachiyomi.presentation.widget

import android.graphics.Bitmap

/** An entry in the updates widget. Its [cover] is null when it has none or it didn't load. */
data class UpdatedEntry(val id: Long, val title: String, val cover: Bitmap?)

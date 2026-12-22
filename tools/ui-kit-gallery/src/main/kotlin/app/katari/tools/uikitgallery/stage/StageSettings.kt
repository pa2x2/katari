package app.katari.tools.uikitgallery.stage

import eu.kanade.domain.ui.model.AppTheme

/** How the stage shows a story: what a person's device and settings would decide in the app. */
data class StageSettings(
    val theme: AppTheme = AppTheme.DEFAULT,
    val dark: Boolean = true,
    val amoled: Boolean = false,
    val size: StageSize = StageSize.Phone,
    val mouse: Boolean = size == StageSize.Desktop,
    val fontScale: StageFontScale = StageFontScale.Default,
    val rightToLeft: Boolean = false,
    val reducedMotion: Boolean = false,
) {
    /** In a window of [size], worked as one that size usually is. */
    fun sized(size: StageSize) = copy(size = size, mouse = StageSettings(size = size).mouse)
}

/** A window in dp, one for each layout the kit switches to. */
enum class StageSize(val title: String, val width: Int, val height: Int) {
    Phone("Phone", 411, 891),
    SmallPhone("Small phone", 320, 640),
    PhoneOnItsSide("Phone on its side", 891, 411),
    Foldable("Foldable", 673, 841),
    Tablet("Tablet", 1024, 768),
    Desktop("Desktop", 1440, 900),
}

enum class StageFontScale(val title: String, val scale: Float) {
    Default("Default", 1f),
    Large("Large", 1.3f),
    Largest("Largest", 2f),
}

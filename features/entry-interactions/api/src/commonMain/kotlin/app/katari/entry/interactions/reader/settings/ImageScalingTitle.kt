package app.katari.entry.interactions.reader.settings

import app.katari.core.image.draw.ImageScaling
import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.*

val ImageScaling.titleRes: StringResource
    get() = when (this) {
        ImageScaling.STANDARD -> MR.strings.image_scaling_standard
        ImageScaling.FSR_1 -> MR.strings.image_scaling_fsr_1
    }

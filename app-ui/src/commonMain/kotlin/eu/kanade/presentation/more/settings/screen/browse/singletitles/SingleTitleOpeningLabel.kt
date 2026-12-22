package eu.kanade.presentation.more.settings.screen.browse.singletitles

import app.katari.core.common.SingleTitleOpening
import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.*

internal val SingleTitleOpening.labelRes: StringResource
    get() = when (this) {
        SingleTitleOpening.CONTENT -> MR.strings.single_titles_open_content
        SingleTitleOpening.DETAILS -> MR.strings.single_titles_open_details
    }

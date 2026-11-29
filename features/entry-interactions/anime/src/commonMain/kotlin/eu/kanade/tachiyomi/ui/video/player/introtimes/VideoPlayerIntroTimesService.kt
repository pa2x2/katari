package eu.kanade.tachiyomi.ui.video.player.introtimes

import app.katari.entry.interactions.anime.introtimes.IntroTimesService
import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.*

internal val IntroTimesService.label: StringResource
    get() = when (this) {
        IntroTimesService.ANISKIP -> MR.strings.intro_times_service_aniskip
        IntroTimesService.THEINTRODB -> MR.strings.intro_times_service_theintrodb
        IntroTimesService.INTRODB -> MR.strings.intro_times_service_introdb
    }

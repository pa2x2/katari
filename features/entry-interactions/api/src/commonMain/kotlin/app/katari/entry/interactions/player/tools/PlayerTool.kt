package app.katari.entry.interactions.player.tools

import app.katari.entry.viewer.settings.tools.ViewerToolCatalogue
import app.katari.entry.viewer.settings.tools.ViewerToolLayout
import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.*

/**
 * The video player's tools, which a profile arranges across its bars and menu; its playback buttons and volume stay
 * where they are. Stored by name: never rename one.
 */
enum class PlayerTool(val title: StringResource) {
    Lock(MR.strings.anime_playback_lock_controls),
    PictureInPicture(MR.strings.pref_enable_anime_picture_in_picture),
    Settings(MR.strings.label_settings),
    Speed(MR.strings.anime_playback_speed),
    Subtitles(MR.strings.pref_anime_subtitles),
    Rotate(MR.strings.anime_playback_rotate),
    Picture(MR.strings.anime_playback_picture),
    Episodes(MR.strings.action_view_episodes),
    Library(MR.strings.add_to_library),
    FullScreen(MR.strings.full_screen),
    OpenInWebView(MR.strings.action_open_in_web_view),
    OpenInBrowser(MR.strings.action_open_in_browser),
    Share(MR.strings.action_share),
    Stats(MR.strings.playback_stats),
    ;

    companion object {
        val catalogue = ViewerToolCatalogue(
            default = ViewerToolLayout(
                topBar = listOf(Lock, PictureInPicture, Settings),
                // Library stands where Episodes does, as no title has both
                bottomRow = listOf(Speed, Subtitles, Rotate, Picture, Episodes, Library, FullScreen),
                menu = listOf(OpenInWebView, OpenInBrowser, Share, Stats),
                notShown = emptyList(),
            ),
            barOnly = setOf(Settings),
        )
    }
}

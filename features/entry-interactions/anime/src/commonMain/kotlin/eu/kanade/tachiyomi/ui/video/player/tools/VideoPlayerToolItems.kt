package eu.kanade.tachiyomi.ui.video.player.tools

import androidx.compose.runtime.Composable
import app.katari.entry.interactions.player.tools.PlayerTool
import app.katari.entry.interactions.source.EntryChildWebViewAction
import app.katari.entry.interactions.source.EntryChildWebViewResolution
import app.katari.entry.viewer.chrome.ui.tools.ViewerToolItem
import app.katari.entry.viewer.chrome.ui.tools.ViewerToolState
import app.katari.entry.viewer.chrome.ui.tools.libraryToolItem
import app.katari.entry.viewer.chrome.ui.window.ViewerFullScreenShortcut
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredroundedfilled.ViewList
import app.katari.icons.materialsymbols.rounded.Fullscreen
import app.katari.icons.materialsymbols.rounded.FullscreenExit
import app.katari.icons.materialsymbols.rounded.Lock
import app.katari.icons.materialsymbols.rounded.MobileRotate
import app.katari.icons.materialsymbols.rounded.PictureInPictureAlt
import app.katari.icons.materialsymbols.rounded.QueryStats
import app.katari.icons.materialsymbols.rounded.Settings
import app.katari.icons.materialsymbols.rounded.Speed
import app.katari.icons.materialsymbols.rounded.Subtitles
import eu.kanade.tachiyomi.ui.video.player.gesture.VideoPlayerShortcuts
import eu.kanade.tachiyomi.ui.video.player.picture.icon
import eu.kanade.tachiyomi.ui.video.player.picture.label
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.PictureFraming
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The player's tools as they are now. A tool the device can't use is left out, so it shows nowhere, arranging included:
 * Lock where the controls can't be locked, Picture-in-picture where the system has none, Rotate where the window
 * doesn't turn or ignores the app's orientation, Full screen where the window has no full screen, and each web page
 * action the platform can't carry out. Speed, Picture and Episodes keep a label by their icon, the speed playing, the
 * framing and the episode list's name.
 */
@Composable
internal fun videoPlayerToolItems(
    /** The title playing while it is always one episode; null for a series. */
    singleTitle: Entry?,
    onToggleLibrary: () -> Unit,
    /** Null where the controls can't be locked. */
    onLock: (() -> Unit)?,
    /** Null where the system has no picture-in-picture. */
    onEnterPictureInPicture: (() -> Unit)?,
    onOpenSettings: () -> Unit,
    playbackSpeedLabel: String,
    onOpenSpeed: () -> Unit,
    /** Whether the stream has subtitles to pick from. */
    subtitlesAvailable: Boolean,
    onOpenSubtitles: () -> Unit,
    /** Null where the window doesn't turn or ignores the app's orientation. */
    onRotate: (() -> Unit)?,
    picture: PictureFraming,
    onTogglePicture: () -> Unit,
    /** Whether there are other episodes to list. */
    listsEpisodes: Boolean,
    onOpenEpisodes: () -> Unit,
    /** Whether the window is in full screen; null where it has none. */
    fullScreen: Boolean?,
    onToggleFullScreen: () -> Unit,
    childWebView: EntryChildWebViewResolution.Available?,
    /** The web page actions the platform can carry out. */
    webViewActions: List<EntryChildWebViewAction>,
    onChildWebViewAction: (EntryChildWebViewAction, EntryChildWebViewResolution.Available) -> Unit,
    statsShown: Boolean,
    onToggleStats: () -> Unit,
): List<ViewerToolItem<PlayerTool>> = buildList {
    if (onLock != null) {
        add(
            ViewerToolItem(
                tool = PlayerTool.Lock,
                icon = MaterialSymbols.Rounded.Lock,
                name = stringResource(PlayerTool.Lock.title),
                onClick = onLock,
            ),
        )
    }
    if (onEnterPictureInPicture != null) {
        add(
            ViewerToolItem(
                tool = PlayerTool.PictureInPicture,
                icon = MaterialSymbols.Rounded.PictureInPictureAlt,
                name = stringResource(PlayerTool.PictureInPicture.title),
                onClick = onEnterPictureInPicture,
                shortcut = VideoPlayerShortcuts.PictureInPicture,
            ),
        )
    }
    add(
        ViewerToolItem(
            tool = PlayerTool.Settings,
            icon = MaterialSymbols.Rounded.Settings,
            name = stringResource(PlayerTool.Settings.title),
            onClick = onOpenSettings,
            shortcut = VideoPlayerShortcuts.Settings,
        ),
    )
    add(
        ViewerToolItem(
            tool = PlayerTool.Speed,
            icon = MaterialSymbols.Rounded.Speed,
            name = stringResource(PlayerTool.Speed.title),
            onClick = onOpenSpeed,
            state = ViewerToolState.Choice(playbackSpeedLabel),
            label = playbackSpeedLabel,
        ),
    )
    add(
        ViewerToolItem(
            tool = PlayerTool.Subtitles,
            icon = MaterialSymbols.Rounded.Subtitles,
            name = stringResource(PlayerTool.Subtitles.title),
            onClick = onOpenSubtitles,
            available = subtitlesAvailable,
        ),
    )
    if (onRotate != null) {
        add(
            ViewerToolItem(
                tool = PlayerTool.Rotate,
                icon = MaterialSymbols.Rounded.MobileRotate,
                name = stringResource(PlayerTool.Rotate.title),
                onClick = onRotate,
            ),
        )
    }
    val pictureLabel = picture.label()
    add(
        ViewerToolItem(
            tool = PlayerTool.Picture,
            icon = picture.icon,
            name = stringResource(PlayerTool.Picture.title),
            onClick = onTogglePicture,
            state = ViewerToolState.Choice(pictureLabel),
            label = pictureLabel,
        ),
    )
    add(
        ViewerToolItem(
            tool = PlayerTool.Episodes,
            icon = MaterialSymbols.AutoMirroredRoundedFilled.ViewList,
            name = stringResource(PlayerTool.Episodes.title),
            onClick = onOpenEpisodes,
            label = stringResource(MR.strings.episodes),
            available = listsEpisodes,
        ),
    )
    add(libraryToolItem(PlayerTool.Library, singleTitle, onToggleLibrary))
    if (fullScreen != null) {
        add(
            ViewerToolItem(
                tool = PlayerTool.FullScreen,
                icon = if (fullScreen) MaterialSymbols.Rounded.FullscreenExit else MaterialSymbols.Rounded.Fullscreen,
                name = stringResource(PlayerTool.FullScreen.title),
                onClick = onToggleFullScreen,
                state = ViewerToolState.Switch(fullScreen),
                shortcut = ViewerFullScreenShortcut,
            ),
        )
    }
    webViewActions.forEach { action ->
        val tool = when (action) {
            EntryChildWebViewAction.OPEN_IN_WEB_VIEW -> PlayerTool.OpenInWebView
            EntryChildWebViewAction.OPEN_IN_BROWSER -> PlayerTool.OpenInBrowser
            EntryChildWebViewAction.SHARE -> PlayerTool.Share
        }
        add(
            ViewerToolItem(
                tool = tool,
                icon = action.icon,
                name = stringResource(tool.title),
                onClick = { childWebView?.let { onChildWebViewAction(action, it) } },
                available = childWebView != null,
            ),
        )
    }
    add(
        ViewerToolItem(
            tool = PlayerTool.Stats,
            icon = MaterialSymbols.Rounded.QueryStats,
            name = stringResource(PlayerTool.Stats.title),
            onClick = onToggleStats,
            state = ViewerToolState.Switch(statsShown),
            shortcut = VideoPlayerShortcuts.Stats,
        ),
    )
}

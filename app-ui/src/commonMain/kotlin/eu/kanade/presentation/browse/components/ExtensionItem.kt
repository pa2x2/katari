package eu.kanade.presentation.browse.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import app.katari.core.platform.currentPlatformContext
import app.katari.presentation.kit.content.LogoSize
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.progress.LoadingIndicator
import app.katari.presentation.kit.surface.Pill
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.ui.di.LocalAppUiGraph
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.extension.model.Extension
import eu.kanade.tachiyomi.extension.model.InstallStep
import eu.kanade.tachiyomi.extension.model.InstalledForm
import eu.kanade.tachiyomi.extension.model.ListedDownload
import eu.kanade.tachiyomi.ui.browse.extension.ExtensionUiModel
import eu.kanade.tachiyomi.util.system.LocaleHelper
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun ExtensionItem(
    item: ExtensionUiModel.Item,
    onClickItem: (Extension) -> Unit,
    onLongClickItem: (Extension) -> Unit,
    onClickItemCancel: (Extension) -> Unit,
    onClickItemShowPrompt: (Extension) -> Unit,
    onClickItemError: (InstallStep.Error) -> Unit,
    onClickItemAction: (Extension) -> Unit,
    onClickItemSecondaryAction: (Extension) -> Unit,
    modifier: Modifier = Modifier,
    libraryTitles: String? = null,
    /** While extensions are being selected, which leaves the row no buttons; one to install can't be. */
    selecting: Boolean = false,
) {
    val extension = item.extension
    val installStep = item.installStep
    val store = when (extension) {
        is Extension.Available -> extension.store
        is Extension.Installed -> extension.store
    }
    SettingsRow(
        title = extension.name,
        modifier = modifier,
        subtitle = store?.name,
        subtitleMaxLines = 1,
        leading = { ExtensionItemIcon(extension = extension, installStep = installStep) },
        trailing = {
            ExtensionItemActions(
                extension = extension,
                installStep = installStep,
                buttons = !selecting,
                onClickItemCancel = onClickItemCancel,
                onClickItemShowPrompt = onClickItemShowPrompt,
                onClickItemError = onClickItemError,
                onClickItemAction = onClickItemAction,
                onClickItemSecondaryAction = onClickItemSecondaryAction,
            )
        },
        enabled = !selecting || extension is Extension.Installed,
        onClick = { onClickItem(extension) },
        onLongClick = { onLongClickItem(extension) },
        below = { ExtensionItemDetails(item, libraryTitles) },
    )
}

/**
 * The extension's icon, which the wait indicator takes the place of while it is being installed. The indicator is a
 * filled shape, so it can't ring the icon: drawn behind it, the icon would cover it.
 */
@Composable
internal fun ExtensionItemIcon(
    extension: Extension,
    installStep: InstallStep,
) {
    val idle = installStep.isCompleted()
    val motion = KatariTheme.motion
    val iconShown by animateFloatAsState(
        targetValue = if (idle) 1f else 0f,
        animationSpec = motion.fade(),
        label = "iconShown",
    )
    Box(contentAlignment = Alignment.Center) {
        // Stays laid out while hidden, so the row keeps its height and the indicator its size
        LocalAppUiGraph.current.sourceRows.ExtensionIcon(
            extension = extension,
            size = LogoSize.Row,
            modifier = Modifier.graphicsLayer { alpha = iconShown },
        )
        AnimatedVisibility(
            visible = !idle,
            modifier = Modifier.matchParentSize(),
            enter = fadeIn(motion.fade()),
            exit = fadeOut(motion.fade()),
        ) {
            LoadingIndicator(modifier = Modifier.fillMaxSize())
        }
    }
}

/** Language, version, library titles and install progress, separated by dots, then any warnings as pills. */
@Composable
private fun ExtensionItemDetails(
    item: ExtensionUiModel.Item,
    libraryTitles: String?,
) {
    val extension = item.extension
    val installStep = item.installStep
    val compatibility = LocalAppUiGraph.current.extensionCompatibility
    val details = buildList {
        if (extension is Extension.Loaded && extension.lang.isNotEmpty()) {
            add(LocaleHelper.getSourceDisplayName(extension.lang, currentPlatformContext()))
        }
        if (extension.versionName.isNotEmpty()) {
            add(extension.versionName)
        }
        if (extension is Extension.Loaded && (extension.form as? InstalledForm.Package)?.isShared == false) {
            add(stringResource(MR.strings.extension_private))
        }
        if (libraryTitles != null) add(libraryTitles)
        when {
            !installStep.isCompleted() -> {
                val progress = when (installStep) {
                    InstallStep.Pending -> MR.strings.ext_pending
                    InstallStep.Downloading -> MR.strings.ext_downloading
                    InstallStep.Installing -> MR.strings.ext_installing
                    InstallStep.AwaitingConfirmation -> MR.strings.ext_awaiting_confirmation
                    InstallStep.Converting -> MR.strings.converting
                    else -> error("Must not show non-install process text")
                }
                add(stringResource(progress))
            }
            installStep == InstallStep.RequiresUserAction -> {
                add(stringResource(MR.strings.ext_requires_user_action))
            }
        }
    }
    val warnings = listOfNotNull(
        (installStep as? InstallStep.Error)?.let { MR.strings.ext_install_error to ContentTone.Error },
        when {
            extension is Extension.NotLoaded -> extension.reason.labelRes?.let { it to ContentTone.Error }
            extension is Extension.Loaded && extension.isObsolete -> MR.strings.ext_obsolete to ContentTone.Warning
            extension is Extension.Available && extension.isTorrent -> MR.strings.ext_torrents_only to ContentTone.Error
            // What else a store lists that can't be installed was built with a library version this app doesn't run
            extension is Extension.Available && !compatibility.isInstallable(extension) ->
                MR.strings.ext_unsupported_sdk to ContentTone.Error
            else -> null
        },
        (extension as? Extension.Loaded)?.sourceConflicts?.takeIf { it.isNotEmpty() }
            ?.let { MR.strings.ext_source_conflict to ContentTone.Warning },
        (MR.strings.ext_sources_turned_off to ContentTone.Secondary).takeIf { item.sourcesTurnedOff },
        (MR.strings.extension_incognito to ContentTone.Secondary).takeIf { item.isIncognito },
        (MR.strings.ext_not_signed to ContentTone.Secondary).takeIf { extension.isFile },
        extension.contentWarning.label?.takeIf { it.onRows }?.let { it.title to it.tone },
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xs),
        verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xxs),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        // One text, so details too long for the line wrap between words instead of leaving a dot at a line's end
        if (details.isNotEmpty()) {
            Text(text = details.joinToLine(" • "), role = TextRole.Supporting, tone = ContentTone.Secondary)
        }
        warnings.forEach { (label, tone) -> ExtensionWarningPill(stringResource(label), tone) }
    }
}

/** A warning about an extension, such as its content warning or a failed install, as its rows show them. */
@Composable
internal fun ExtensionWarningPill(text: String, tone: ContentTone) {
    Pill(
        text = text,
        container = when (tone) {
            ContentTone.Error -> SurfaceContainer.ErrorContainer
            ContentTone.Warning -> SurfaceContainer.WarningContainer
            else -> SurfaceContainer.SecondaryContainer
        },
        role = TextRole.Badge,
    )
}

/** A file extension, which nobody signs: its store vouches for it. */
private val Extension.isFile: Boolean
    get() = when (this) {
        is Extension.Available -> download is ListedDownload.File
        is Extension.Installed -> form is InstalledForm.File
    }

/**
 * Only the reasons the user can act on are worth naming in the row; the rest all mean "broken" to
 * them and are spelled out in [ExtensionNotLoadedDialog] instead.
 */
private val Extension.NotLoaded.Reason.labelRes: StringResource?
    get() = when (this) {
        is Extension.NotLoaded.Reason.Untrusted -> MR.strings.ext_untrusted
        Extension.NotLoaded.Reason.Filtered -> MR.strings.ext_filtered
        is Extension.NotLoaded.Reason.SourceConflicts -> MR.strings.ext_source_conflict
        // Nothing the user can do about it, but unlike a broken extension, updating won't change it
        Extension.NotLoaded.Reason.Torrent -> MR.strings.ext_torrents_only
        // Updating the extension or the app fixes it, and the dialog says which
        is Extension.NotLoaded.Reason.UnsupportedLibVersion -> MR.strings.ext_unsupported_sdk
        // Reinstalling fixes it
        Extension.NotLoaded.Reason.Damaged -> MR.strings.ext_damaged
        // Like torrents, nothing the user can do about it until a later Katari provides what it needs
        is Extension.NotLoaded.Reason.Failed -> MR.strings.platform_gap_label.takeIf { missingPlatformMember != null }
        // The section header already says these aren't loaded; the dialog says why
        Extension.NotLoaded.Reason.Unsigned,
        Extension.NotLoaded.Reason.Malformed,
        Extension.NotLoaded.Reason.Unreadable,
        -> null
    }

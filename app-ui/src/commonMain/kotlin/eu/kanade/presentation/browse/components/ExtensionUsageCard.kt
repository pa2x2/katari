package eu.kanade.presentation.browse.components

import androidx.compose.runtime.Composable
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.SettingsRow
import eu.kanade.presentation.components.relativeDateText
import eu.kanade.tachiyomi.ui.browse.extension.details.ExtensionUsageUiModel
import eu.kanade.tachiyomi.ui.browse.source.browse.preset.displayName
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.i18n.text.joinToNames
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/** What the profiles have from an extension, so it is clear what uninstalling it would affect. */
@Composable
internal fun ExtensionUsageCard(usage: ExtensionUsageUiModel, onShowTitles: (librarySearch: String) -> Unit) {
    val titles = usage.usage.titlesByProfile
    val feeds = usage.usage.feedsByProfile
    RowGroup(
        rows = buildList {
            add {
                SettingsRow(
                    title = stringResource(MR.strings.extension_used_library),
                    subtitle = titleCountText((titles[usage.openProfileId] ?: 0).toInt()),
                    onClick = usage.librarySearch?.let { { onShowTitles(it) } },
                    opensPage = usage.librarySearch != null,
                )
            }
            usage.profileNames
                .filterKeys { it != usage.openProfileId && (it in titles || it in feeds) }
                .forEach { (profileId, name) ->
                    add {
                        val feedCount = feeds[profileId].orEmpty().size
                        SettingsRow(
                            title = stringResource(MR.strings.extension_used_profile, name),
                            subtitle = listOfNotNull(
                                titles[profileId]?.let { titleCountText(it.toInt()) },
                                pluralStringResource(MR.plurals.browse_feed_count, feedCount, feedCount)
                                    .takeIf { feedCount > 0 },
                            ).joinToLine(),
                        )
                    }
                }
            add {
                SettingsRow(
                    title = stringResource(MR.strings.last_read),
                    subtitle = usage.usage.lastReadAt?.let { relativeDateText(it) }
                        ?: stringResource(MR.strings.relative_time_span_never),
                )
            }
            if (usage.feeds.isNotEmpty()) {
                add {
                    SettingsRow(
                        title = stringResource(MR.strings.feeds),
                        subtitle = usage.feeds
                            .map { it.title?.takeIf(String::isNotBlank) ?: it.preset.displayName() }
                            .distinct()
                            .joinToNames(),
                    )
                }
            }
        },
    )
}

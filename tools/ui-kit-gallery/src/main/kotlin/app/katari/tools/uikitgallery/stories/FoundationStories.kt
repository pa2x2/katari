package app.katari.tools.uikitgallery.stories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.text.style.TextOverflow
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.ArrowDownward
import app.katari.icons.materialsymbols.rounded.Download
import app.katari.icons.materialsymbols.rounded.Favorite
import app.katari.icons.materialsymbols.rounded.Folder
import app.katari.icons.materialsymbols.rounded.Lock
import app.katari.icons.materialsymbols.rounded.Notifications
import app.katari.icons.materialsymbols.rounded.Person
import app.katari.icons.materialsymbols.rounded.QueryStats
import app.katari.icons.materialsymbols.rounded.Star
import app.katari.icons.materialsymbols.rounded.Sync
import app.katari.icons.materialsymbols.rounded.Translate
import app.katari.presentation.kit.content.Badge
import app.katari.presentation.kit.content.BadgeGroup
import app.katari.presentation.kit.content.BadgeTone
import app.katari.presentation.kit.content.BadgedBox
import app.katari.presentation.kit.content.CoverBadges
import app.katari.presentation.kit.content.DotBadge
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.content.IconBadge
import app.katari.presentation.kit.content.InlineIcon
import app.katari.presentation.kit.content.LeadTitle
import app.katari.presentation.kit.content.LinkText
import app.katari.presentation.kit.content.LogoFrame
import app.katari.presentation.kit.content.LogoSize
import app.katari.presentation.kit.content.NotificationBadge
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.content.TonedSpan
import app.katari.presentation.kit.content.TonedText
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.SettingsRow
import app.katari.presentation.kit.mascot.Pon
import app.katari.presentation.kit.mascot.PonCut
import app.katari.presentation.kit.mascot.PonFace
import app.katari.presentation.kit.mascot.PonOnRows
import app.katari.presentation.kit.mascot.PonPose
import app.katari.presentation.kit.mascot.PonSpeech
import app.katari.presentation.kit.shortcut.ShortcutKeyCaps
import app.katari.presentation.kit.shortcut.ShortcutKeys
import app.katari.presentation.kit.surface.ArtworkTile
import app.katari.presentation.kit.surface.ArtworkTileSize
import app.katari.presentation.kit.surface.Avatar
import app.katari.presentation.kit.surface.AvatarSize
import app.katari.presentation.kit.surface.AvatarTile
import app.katari.presentation.kit.surface.LetterTile
import app.katari.presentation.kit.surface.Surface
import app.katari.presentation.kit.surface.SurfaceContainer
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.tools.uikitgallery.story.SideBySide
import app.katari.tools.uikitgallery.story.Specimen
import app.katari.tools.uikitgallery.story.specimens
import tachiyomi.i18n.text.joinToLine
import kotlin.random.Random

internal val FoundationStories = listOf(
    specimens("text-roles", "Text roles", "Text") {
        TextRole.entries.forEach { role ->
            Specimen(role.name) { Text("Vinland Saga 12, хроники 物語", role = role) }
        }
    },
    specimens("lead-titles", "Titles of works", "LeadTitle") {
        LeadTitles.forEach { (what, title) ->
            Specimen(what) { LeadTitle(title, Modifier.fillMaxWidth(LEAD_TITLE_SHARE)) }
        }
    },
    // Each text runs its own way and lines up with the window's start; a line of several keeps their order
    specimens("text-directions", "Languages that run the other way", "Text", "TonedText") {
        Specimen("Titles") {
            MixedTitles.forEach { Text(it, Modifier.fillMaxWidth(), role = TextRole.ItemTitle) }
        }
        Specimen("A line of parts") {
            MixedTitles.forEach { Text(listOf(it, "12", "MangaDex").joinToLine(), role = TextRole.Supporting) }
        }
        Specimen("TonedText") {
            TonedText(MixedTitles.take(2).map(::TonedSpan) + TonedSpan("3 failed", ContentTone.Error))
        }
        Specimen("Cut off") {
            MixedTitles.take(2).forEach {
                Text(it, Modifier.fillMaxWidth(CUT_TITLE_SHARE), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Specimen("Figures") {
            SideBySide { listOf("+3", "1:02 / 24:00", "-15%").forEach { Text(it, role = TextRole.Label) } }
        }
        Specimen("Rows", bleeds = true) {
            RowGroup {
                MixedTitles.take(2).forEach { title ->
                    row { SettingsRow(title, subtitle = title, icon = MaterialSymbols.Rounded.Folder, onClick = {}) }
                }
            }
        }
    },
    specimens("text-tones", "Content tones", "TonedText", "LinkText", "Icon", "InlineIcon", "ContentOn") {
        ContentTone.entries.forEach { tone ->
            Specimen(tone.name) {
                SideBySide {
                    Icon(MaterialSymbols.Rounded.Favorite, null, tone = tone)
                    Text("Body text in this tone", role = TextRole.Body, tone = tone)
                    InlineIcon(MaterialSymbols.Rounded.Sync, null, TextRole.Supporting, tone = tone)
                    Text("and supporting", role = TextRole.Supporting, tone = tone)
                }
            }
        }
        Specimen("TonedText") {
            TonedText(
                listOf(
                    TonedSpan("12 chapters"),
                    TonedSpan("3 failed", ContentTone.Error),
                    TonedSpan("paused", ContentTone.Warning),
                ),
            )
        }
        Specimen("LinkText, with and without a place to go") {
            SideBySide {
                LinkText("Studio Bones", onClick = {})
                LinkText("Studio Bones", onClick = null)
            }
        }
    },
    specimens("containers-colours", "Container roles", "Surface", "Modifier.background") {
        SurfaceContainer.entries.filter { it != SurfaceContainer.None }.forEach { container ->
            Surface(Modifier.fillMaxWidth(), container = container) {
                Row(
                    Modifier.padding(KatariTheme.spacing.m),
                    horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(container.name, role = TextRole.ItemTitle)
                    Text("Secondary", role = TextRole.Supporting)
                    Text("Primary", role = TextRole.Label, tone = ContentTone.Primary)
                    Text("Error", role = TextRole.Label, tone = ContentTone.Error)
                }
            }
        }
    },
    specimens("mascot", "Pon", "Pon", "PonOnRows") {
        Specimen("Poses, whole") {
            SideBySide { PonPose.entries.forEach { Pon(it, PonCut.Whole) } }
        }
        Specimen("Poses, bust and small bust") {
            SideBySide {
                PonPose.entries.forEach { Pon(it, PonCut.Bust) }
                PonPose.entries.forEach { Pon(it, PonCut.SmallBust) }
            }
        }
        Specimen("Faces") {
            SideBySide { PonFace.entries.forEach { Pon(it) } }
        }
        Specimen("PonOnRows", bleeds = true) {
            PonOnRows(PonPose.Hello)
            RowGroup {
                row { SettingsRow("Downloads", icon = MaterialSymbols.Rounded.Download, onClick = {}) }
                row { SettingsRow("Statistics", icon = MaterialSymbols.Rounded.QueryStats, onClick = {}) }
            }
        }
        Specimen("PonOnRows saying something", bleeds = true) {
            PonOnRows(PonPose.Hello, speech = SamplePonSpeech)
            RowGroup {
                row { SettingsRow("Downloads", icon = MaterialSymbols.Rounded.Download, onClick = {}) }
            }
        }
    },
    specimens(
        "badges",
        "Badges",
        "Badge", "DotBadge", "BadgeGroup", "CoverBadges", "NotificationBadge", "BadgedBox", "IconBadge",
        "ShortcutKeyCaps",
    ) {
        Specimen("Tones") {
            SideBySide { BadgeTone.entries.forEach { Badge(it.name, tone = it) } }
        }
        Specimen("With an icon, an icon alone, grouped, a dot") {
            SideBySide {
                Badge("12", icon = MaterialSymbols.Rounded.Download)
                Badge(MaterialSymbols.Rounded.Folder, "Local source")
                BadgeGroup {
                    Badge("4", tone = BadgeTone.Tertiary)
                    Badge("128", tone = BadgeTone.Primary)
                    Badge("EN")
                }
                DotBadge("Not watched yet")
            }
        }
        Specimen("CoverBadges on covers of three widths") {
            Row(horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m)) {
                listOf(1, 2, 3).forEach { share ->
                    Box(Modifier.weight(share.toFloat())) {
                        SampleCover(share)
                        CoverBadges(
                            start = {
                                Badge("4", tone = BadgeTone.Tertiary)
                                Badge("128", tone = BadgeTone.Primary)
                            },
                            end = { Badge("EN") },
                        )
                    }
                }
            }
        }
        Specimen("NotificationBadge: a dot, one digit, two, over the limit") {
            SideBySide {
                listOf(null, 3, 42, 1234).forEach { count ->
                    BadgedBox(badge = { NotificationBadge(count = count) }) {
                        Icon(MaterialSymbols.Rounded.Notifications, null)
                    }
                }
            }
        }
        Specimen("IconBadge") { IconBadge(MaterialSymbols.Rounded.ArrowDownward) }
        Specimen("ShortcutKeyCaps") {
            ShortcutKeyCaps(listOf(ShortcutKeys.Chord(Key.F, "F", ctrl = true), ShortcutKeys.Chord(Key.Slash, "/")))
        }
    },
    specimens(
        "avatars",
        "Avatars, logos and tiles",
        "AvatarTile",
        "Avatar",
        "LogoFrame",
        "LetterTile",
        "ArtworkTile",
    ) {
        Specimen("Avatar sizes, with a badge") {
            SideBySide {
                AvatarSize.entries.forEachIndexed { index, size -> Avatar(index.toLong(), size) }
                Avatar(5, AvatarSize.Row, badge = MaterialSymbols.Rounded.Lock)
                Avatar(6, AvatarSize.Bar, badge = MaterialSymbols.Rounded.Lock)
            }
        }
        Specimen("Avatar colours by seed") {
            SideBySide { repeat(AVATAR_SEEDS) { Avatar(Random(it).nextLong(), AvatarSize.Row) } }
        }
        Specimen("AvatarTile, unselected and selected") {
            SideBySide {
                listOf(false, true).forEach { selected ->
                    AvatarTile(1, selected, onClick = {}, caption = { Text("Personal", role = TextRole.Body) }) {
                        Icon(MaterialSymbols.Rounded.Person, null, Modifier.align(Alignment.Center))
                    }
                }
            }
        }
        Specimen("LogoFrame sizes, with the LetterTile that stands in for a logo") {
            SideBySide {
                LogoSize.entries.forEach { size -> LogoFrame(size) { LetterTile("Katari", Modifier.fillMaxSize()) } }
            }
        }
        Specimen("ArtworkTile sizes") {
            SideBySide {
                ArtworkTileSize.entries.forEach { size ->
                    ArtworkTile(size) { Icon(MaterialSymbols.Rounded.Translate, null) }
                }
            }
        }
    },
)

private const val AVATAR_SEEDS = 12

/** How much of a phone's width a title has beside the cover. */
private const val LEAD_TITLE_SHARE = 0.58f

private val MixedTitles = listOf("Vinland Saga (2019)", "ألف ليلة وليلة (2019)", "Vinland Saga: ألف ليلة!")
private const val CUT_TITLE_SHARE = 0.3f

private val LeadTitles = listOf(
    "One word" to "Monster",
    "A few words" to "Vinland Saga",
    "A sentence" to "Frieren: Beyond Journey's End",
    "Too long for four lines at the middle sizes" to
        "That Time I Got Reincarnated as a Slime: The Ways of the Monster Nation",
    "A word wider than the room" to "Donaudampfschifffahrtsgesellschaftskapitän",
    "Japanese" to "葬送のフリーレン",
    "Long Japanese" to "無職転生 〜異世界行ったら本気だす〜 蛇足編と失業編、そして幼年期の物語",
    "Russian" to "Провожающая в последний путь Фрирен",
    "Thai" to "คำอธิษฐานในวันที่จากลา",
    "Arabic" to "فريرن: ما بعد نهاية الرحلة",
    "Too long to show whole" to
        "The Reincarnated Swordsman Who Was Thrown Out of the Hero's Party for Being Too Weak Opens a Small Bakery " +
        "at the Edge of the Demon King's Forest, and Somehow Every Princess, Dragon and Retired General in the " +
        "Kingdom Keeps Coming Back for the Bread, Although All I Ever Wanted Was to Sleep Until Noon",
)

internal val SamplePonSpeech = PonSpeech(
    text = "Enjoying Katari?",
    action = "Star on GitHub",
    icon = MaterialSymbols.Rounded.Star,
    onAction = {},
    onClose = {},
)

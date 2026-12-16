package app.katari.entry.interactions.newchapters

import dev.icerock.moko.resources.StringResource
import tachiyomi.domain.library.model.EntryRuleMode
import tachiyomi.i18n.*

/** The mode as a segment of a choice between the three, which on a phone has no room for "Library rules". */
val EntryRuleMode.choiceLabel: StringResource
    get() = when (this) {
        EntryRuleMode.FOLLOW_RULES -> MR.strings.entry_rule_mode_follow_short
        EntryRuleMode.ALWAYS -> MR.strings.always
        EntryRuleMode.NEVER -> MR.strings.lock_never
    }

/** What a screen reader says for [choiceLabel]'s segment. */
val EntryRuleMode.choiceDescription: StringResource
    get() = when (this) {
        EntryRuleMode.FOLLOW_RULES -> MR.strings.entry_rule_mode_follow
        EntryRuleMode.ALWAYS, EntryRuleMode.NEVER -> choiceLabel
    }

/** Which new chapters the kind works on, given whether they download. */
val EntryNewChapterWork.statusLabel: StringResource
    get() = when {
        mode == EntryRuleMode.NEVER -> MR.strings.chapter_work_new_never
        worksOn && mode == EntryRuleMode.ALWAYS -> MR.strings.chapter_work_new_always
        worksOn -> MR.strings.chapter_work_new_by_default
        mode == EntryRuleMode.ALWAYS -> MR.strings.chapter_work_new_only_yours
        onByDefault -> MR.strings.chapter_work_new_not_downloaded
        else -> MR.strings.chapter_work_new_off_by_default
    }

/** The entry asked for the work, but its new chapters don't download, so only chapters downloaded by hand get it. */
val EntryNewChapterWork.statusWarns: Boolean
    get() = mode == EntryRuleMode.ALWAYS && !worksOn

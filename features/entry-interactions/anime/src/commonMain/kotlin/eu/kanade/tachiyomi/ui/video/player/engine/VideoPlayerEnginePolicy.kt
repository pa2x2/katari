package eu.kanade.tachiyomi.ui.video.player.engine

import app.katari.video.engine.spi.player.VideoPlayerError
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.ui.video.player.VideoPlayerProblem
import tachiyomi.domain.entry.model.PlayerEngineOverride
import tachiyomi.i18n.*

/*
 * How Auto picks the engine. Every stream starts on the built-in player unless the title says otherwise, or mpv is
 * available and the source gives the stream mpv options or the series enhances its picture. Auto moves to mpv when the built-in
 * player fails to parse or decode the stream, or when it plays without something mpv could show or do.
 * A parsing or decoding error in mpv sends Auto back to the built-in player, unless that one failed already: neither
 * engine is ever tried twice for a stream, so the two can't take turns failing.
 */

internal fun startEngineRun(
    override: PlayerEngineOverride?,
    mpv: MpvAvailability,
    sourceAsksMpv: Boolean = false,
    enhances: Boolean = false,
): VideoPlayerEngineRun {
    val engine = override?.engine?.takeIf { it != VideoPlayerEngine.Mpv || mpv == MpvAvailability.Available }
    val autoReason = when {
        sourceAsksMpv -> EngineSwitchReason.SourceAsks
        enhances -> EngineSwitchReason.Enhancement
        else -> null
    }
    return when {
        engine != null -> VideoPlayerEngineRun(engine)
        override == null && autoReason != null && mpv == MpvAvailability.Available ->
            VideoPlayerEngineRun(VideoPlayerEngine.Mpv, autoReason)
        else -> VideoPlayerEngineRun(VideoPlayerEngine.BuiltIn)
    }
}

internal sealed interface EngineFailureOutcome {
    /** Plays on in another engine, from where the failed one stopped. */
    data class Switch(val run: VideoPlayerEngineRun) : EngineFailureOutcome

    data class Show(val problem: EngineProblem) : EngineFailureOutcome
}

/** What the problem screen shows when playback can't go on by itself. */
internal sealed interface EngineProblem {
    /** Not an engine's doing, or there is nothing to try instead: the problem screen as for any other error. */
    data class Playback(val problem: VideoPlayerProblem) : EngineProblem

    data class BothFailed(val failures: List<EngineFailure>) : EngineProblem

    /** The engine the title's override picks failed; [other] might play the stream. */
    data class OverrideFailed(val failures: List<EngineFailure>, val other: VideoPlayerEngine) : EngineProblem

    /** The built-in player failed and Auto would use mpv, but its add-on has to be installed or updated first. */
    data class NeedsAddon(val failures: List<EngineFailure>, val update: Boolean) : EngineProblem
}

/** [category] is the player's error's, and [problem] what the error maps to. */
internal fun onEngineFailure(
    run: VideoPlayerEngineRun,
    override: PlayerEngineOverride?,
    category: VideoPlayerError.Category,
    problem: VideoPlayerProblem,
    mpv: MpvAvailability,
): EngineFailureOutcome {
    if (category != VideoPlayerError.Category.Unplayable) {
        return EngineFailureOutcome.Show(EngineProblem.Playback(problem))
    }
    val failures = run.failures + EngineFailure(run.engine, problem.details)
    val other = run.engine.other
    val otherPlayable = other == VideoPlayerEngine.BuiltIn || mpv == MpvAvailability.Available
    val shown = when {
        run.failed(other) -> EngineProblem.BothFailed(failures)
        // The override's engine failed; one that couldn't be used for it falls through to Auto.
        override?.engine == run.engine && !run.tryOnce -> if (otherPlayable) {
            EngineProblem.OverrideFailed(failures, other)
        } else {
            EngineProblem.Playback(problem)
        }
        otherPlayable -> return EngineFailureOutcome.Switch(
            VideoPlayerEngineRun(
                engine = other,
                reason = when (other) {
                    VideoPlayerEngine.Mpv -> EngineSwitchReason.BuiltInFailed
                    VideoPlayerEngine.BuiltIn -> EngineSwitchReason.MpvFailed
                },
                failures = failures,
            ),
        )
        mpv.installable -> EngineProblem.NeedsAddon(failures, update = mpv == MpvAvailability.NeedsUpdate)
        else -> EngineProblem.Playback(problem)
    }
    return EngineFailureOutcome.Show(shown)
}

internal sealed interface MpvSignalOutcome {
    data class Switch(val run: VideoPlayerEngineRun) : MpvSignalOutcome

    /** mpv would be better, but its add-on is missing: say so once per title. */
    data class Hint(val reason: EngineSwitchReason) : MpvSignalOutcome

    data object None : MpvSignalOutcome
}

/** The built-in player plays, but without something mpv could show, for the [reason] given. */
internal fun onMpvSignal(
    run: VideoPlayerEngineRun,
    override: PlayerEngineOverride?,
    reason: EngineSwitchReason,
    mpv: MpvAvailability,
    hintShown: Boolean,
): MpvSignalOutcome = when {
    run.engine == VideoPlayerEngine.Mpv || !run.autoMayMoveToMpv(override) -> MpvSignalOutcome.None
    mpv == MpvAvailability.Available -> MpvSignalOutcome.Switch(
        VideoPlayerEngineRun(VideoPlayerEngine.Mpv, reason, run.failures),
    )
    mpv.installable && !hintShown && reason.hint != null -> MpvSignalOutcome.Hint(reason)
    else -> MpvSignalOutcome.None
}

/** What picking a track only mpv plays does while the built-in player plays. */
internal enum class MpvTrackPick {
    /** Auto moves to mpv, which plays the pick. */
    Switches,

    /** The mpv add-on has to be installed or updated first. */
    NeedsAddon,

    /** The title is set to the built-in player, mpv already failed this stream, or its add-on can't be used. */
    Unavailable,
}

internal fun mpvTrackPick(
    run: VideoPlayerEngineRun,
    override: PlayerEngineOverride?,
    mpv: MpvAvailability,
): MpvTrackPick = when {
    run.autoMayMoveToMpv(override) -> when {
        mpv == MpvAvailability.Available -> MpvTrackPick.Switches
        mpv.installable -> MpvTrackPick.NeedsAddon
        else -> MpvTrackPick.Unavailable
    }
    // An mpv override plays on the built-in player while its add-on can't be used; with the add-on it plays in mpv.
    override == PlayerEngineOverride.MPV && mpv.installable -> MpvTrackPick.NeedsAddon
    else -> MpvTrackPick.Unavailable
}

/** Why the series' upscaling, scaling filter and sharpening can't run in the player playing it now (D022, D024). */
internal enum class EnhancementBlock(val reason: StringResource) {
    NeedsAddon(MR.strings.anime_player_engine_mpv_missing),
    BuiltInChosen(MR.strings.video_enhancement_built_in_cant_enhance),
    MpvCantPlay(MR.strings.video_enhancement_mpv_cant_play),

    /** The one engine there draws in software, where shaders don't run. */
    NoGpu(MR.strings.video_enhancement_no_gpu),
}

/**
 * What keeps the series' picture enhancement from running in the player playing now, where [pictureShaders] says
 * whether that player runs shaders; null when it runs, or when picking it moves Auto to mpv.
 */
internal fun enhancementBlock(
    pictureShaders: Boolean,
    run: VideoPlayerEngineRun,
    override: PlayerEngineOverride?,
    mpv: MpvAvailability,
): EnhancementBlock? = when {
    pictureShaders -> null
    mpv == MpvAvailability.Absent -> EnhancementBlock.NoGpu
    override == PlayerEngineOverride.BUILT_IN -> EnhancementBlock.BuiltInChosen
    else -> when (mpvTrackPick(run, override, mpv)) {
        MpvTrackPick.Switches -> null
        MpvTrackPick.NeedsAddon -> EnhancementBlock.NeedsAddon
        MpvTrackPick.Unavailable -> EnhancementBlock.MpvCantPlay
    }
}

// Auto moves only for the title's Auto choice, and never back to an engine that failed the stream.
private fun VideoPlayerEngineRun.autoMayMoveToMpv(override: PlayerEngineOverride?): Boolean =
    override == null && !tryOnce && !failed(VideoPlayerEngine.Mpv)

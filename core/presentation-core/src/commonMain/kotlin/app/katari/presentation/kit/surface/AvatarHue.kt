package app.katari.presentation.kit.surface

/** The hue on the colour wheel, in degrees, that an avatar's gradient starts from. */
internal fun avatarHue(seed: Long): Long = seed.mod(FULL_TURN)

/**
 * A seed for a new avatar that stands apart from those of [taken]: its hue is halfway across the widest gap between
 * theirs. When gaps tie, the first one round the wheel wins, so the same avatars always give the same seed. A new
 * profile takes its colour from this, so it never looks like a profile that is already there.
 */
fun distinctAvatarSeed(taken: Collection<Long>): Long {
    val hues = taken.map(::avatarHue).distinct().sorted()
    if (hues.isEmpty()) return 0
    val (start, width) = hues
        .mapIndexed { index, hue -> hue to hues.getOrElse(index + 1) { hues.first() + FULL_TURN } - hue }
        .maxBy { (_, width) -> width }
    return (start + width / 2).mod(FULL_TURN)
}

internal const val FULL_TURN = 360L

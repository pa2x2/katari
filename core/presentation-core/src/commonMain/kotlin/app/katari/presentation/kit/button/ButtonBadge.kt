package app.katari.presentation.kit.button

/** A mark pinned to an icon button for what waits behind it. */
sealed interface ButtonBadge {
    /** How many wait, such as filters turned on or changes not sent yet; none shows while it is 0. */
    data class Count(val count: Int) : ButtonBadge

    /**
     * A dot for something new to look at, such as settings another device changed here; [description] names it to
     * accessibility services, which can't see the dot.
     */
    data class New(val description: String) : ButtonBadge
}

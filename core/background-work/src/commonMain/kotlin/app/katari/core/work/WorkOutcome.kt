package app.katari.core.work

/** How one run of background work ended. */
enum class WorkOutcome {
    Done,

    /** Run it again after the work's backoff. */
    RetryLater,

    /** Give up; nothing runs the work again until it is started anew. Work behind it goes ahead. */
    Failed,
}

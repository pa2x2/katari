package app.katari.telemetry.crash

/**
 * Takes the frames of Android's start and main thread loop off the bottom of an exception event's stacks. They say
 * nothing about the crash and change between Android versions, while PostHog groups crashes by every frame, so with
 * them one crash becomes an issue per Android version.
 *
 * Only the unbroken run at the bottom goes: the same classes further up, such as an `ActivityThread` opening a screen,
 * tell where the crash happened. The run needn't begin where the app starts, since PostHog cuts the bottom off long
 * stacks. A stack of nothing else stays whole, as PostHog groups a crash without a stack by its message.
 */
internal fun withoutMainLoopFrames(properties: Map<String, Any>): Map<String, Any> {
    val exceptions = properties[EXCEPTION_LIST] as? List<*> ?: return properties
    return properties + (EXCEPTION_LIST to exceptions.map(::trimException))
}

private fun trimException(exception: Any?): Any? {
    val stack = (exception as? Map<*, *>)?.get(STACK) as? Map<*, *> ?: return exception
    // PostHog lists a stack from its bottom to the crash
    val frames = stack[FRAMES] as? List<*> ?: return exception
    val kept = frames.dropWhile(::isMainLoop)
    if (kept.isEmpty()) return exception
    return exception + (STACK to stack + (FRAMES to kept))
}

private fun isMainLoop(frame: Any?): Boolean {
    val className = (frame as? Map<*, *>)?.get("module") as? String ?: return false
    return when (className.substringBefore('$')) {
        "com.android.internal.os.ZygoteInit",
        "com.android.internal.os.RuntimeInit",
        "java.lang.reflect.Method",
        "android.os.Looper",
        "android.os.Handler",
        "android.view.Choreographer",
        -> true
        "android.app.ActivityThread" -> frame["function"] == "main"
        else -> false
    }
}

private const val EXCEPTION_LIST = "\$exception_list"
private const val STACK = "stacktrace"
private const val FRAMES = "frames"

package app.katari.telemetry.crash

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class MainLoopFramesTest {
    @Test
    fun `one crash has the same stack on every Android version, and keeps the system frames that tell where it was`() {
        val start = listOf(
            "com.android.internal.os.ZygoteInit" to "main",
            "com.android.internal.os.RuntimeInit\$MethodAndArgsCaller" to "run",
            "java.lang.reflect.Method" to "invoke",
            "android.app.ActivityThread" to "main",
            "android.os.Looper" to "loop",
            "android.os.Looper" to "loopOnce",
            "android.os.Handler" to "dispatchMessage",
        )
        val crash = listOf(
            "android.app.ActivityThread\$H" to "handleMessage",
            "android.app.ActivityThread" to "performLaunchActivity",
            "java.lang.reflect.Method" to "invoke",
            "app.katari.Example" to "onCreate",
        )
        val android17 = start + ("android.os.Handler" to "dispatchMessageImpl")

        trimmed(start + crash) shouldBe crash
        trimmed(android17 + crash) shouldBe crash
        // PostHog cut the bottom off a long stack
        trimmed(android17.drop(5) + crash) shouldBe crash
    }

    @Test
    fun `a stack of only the main loop stays whole`() {
        val loop = listOf(
            "android.app.ActivityThread" to "main",
            "android.os.Looper" to "loop",
        )

        trimmed(loop) shouldBe loop
    }

    private fun trimmed(stack: List<Pair<String, String>>): List<Pair<Any?, Any?>> {
        val frames = stack.map { (module, function) -> mapOf("module" to module, "function" to function) }
        val event = mapOf(
            "\$exception_list" to listOf(mapOf("type" to "Example", "stacktrace" to mapOf("frames" to frames))),
        )
        val exception = (withoutMainLoopFrames(event).getValue("\$exception_list") as List<*>).single() as Map<*, *>
        val result = (exception["stacktrace"] as Map<*, *>)["frames"] as List<*>
        return result.map { frame -> (frame as Map<*, *>).let { it["module"] to it["function"] } }
    }
}

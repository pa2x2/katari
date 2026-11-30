package app.katari.telemetry.freeze

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class ApplicationNotRespondingTraceTest {
    @Test
    fun `a freeze carries the main thread's Java frames, and every thread's state and locks without native frames`() {
        val trace = ApplicationNotRespondingTrace(
            """
            Subject: Input dispatching timed out (app.katari/MainActivity is not responding. Waited 5001ms)
            RssKb: 376588

            ----- pid 8213 at 2026-11-09 14:02:11.482913517+0100 -----
            Cmd line: app.katari
            Build fingerprint: 'google/bluejay/bluejay:17/CP1A.261005.003/14218761:user/release-keys'
            ABI: 'arm64'

            "Signal Catcher" daemon prio=10 tid=2 Runnable
              | group="system" sCount=0 ucsCount=0 flags=0 obj=0x15340228 self=0xb400007b2c8a1380
              | state=R schedstat=( 1203 0 1 ) utm=0 stm=0 core=2 HZ=100
              at dalvik.system.VMStack.getThreadStackTrace(Native method)

            "main" prio=5 tid=1 Blocked
              | group="main" sCount=1 ucsCount=0 flags=1 obj=0x72c1e9b0 self=0xb400007b2c87d7b0
              | sysTid=8213 nice=-10 cgrp=top-app sched=0/0 handle=0x7d8e3214f8
              | state=S schedstat=( 7238817179 2525141124 10292 ) utm=671 stm=52 core=3 HZ=100
              | held mutexes=
              at app.katari.library.LibraryCache.load(LibraryCache.kt:48)
              - waiting to lock <0x0e9a2b1c> (a java.lang.Object) held by thread 24
              at app.katari.library.LibraryScreenModel${'$'}refresh${'$'}1.invokeSuspend(Unknown Source:12)
              at java.lang.Object.wait(Native method)
              at a.b.c(SourceFile)
              native: #00 pc 000000000008f0d8  /apex/com.android.runtime/lib64/bionic/libc.so (__futex_wait+8)
              at android.os.Handler.handleCallback(Handler.java:991)

            "DefaultDispatcher-worker-1" daemon prio=5 tid=24 Runnable
              | state=R schedstat=( 9120044 1022 31 ) utm=1 stm=0 core=0 HZ=100
              at app.katari.library.LibraryCache.write(LibraryCache.kt:90)
              - locked <0x0e9a2b1c> (a java.lang.Object)
            """.trimIndent(),
        )

        trace.reason shouldBe "Input dispatching timed out (app.katari/MainActivity is not responding. Waited 5001ms)"
        trace.mainThreadStack shouldBe listOf(
            StackTraceElement("app.katari.library.LibraryCache", "load", "LibraryCache.kt", 48),
            StackTraceElement("app.katari.library.LibraryScreenModel\$refresh\$1", "invokeSuspend", null, 12),
            StackTraceElement("java.lang.Object", "wait", null, -2),
            StackTraceElement("a.b", "c", "SourceFile", -1),
            StackTraceElement("android.os.Handler", "handleCallback", "Handler.java", 991),
        )
        trace.javaThreads shouldBe """
            "Signal Catcher" daemon prio=10 tid=2 Runnable
              | state=R schedstat=( 1203 0 1 ) utm=0 stm=0 core=2 HZ=100
              at dalvik.system.VMStack.getThreadStackTrace(Native method)

            "main" prio=5 tid=1 Blocked
              | state=S schedstat=( 7238817179 2525141124 10292 ) utm=671 stm=52 core=3 HZ=100
              at app.katari.library.LibraryCache.load(LibraryCache.kt:48)
              - waiting to lock <0x0e9a2b1c> (a java.lang.Object) held by thread 24
              at app.katari.library.LibraryScreenModel${'$'}refresh${'$'}1.invokeSuspend(Unknown Source:12)
              at java.lang.Object.wait(Native method)
              at a.b.c(SourceFile)
              at android.os.Handler.handleCallback(Handler.java:991)

            "DefaultDispatcher-worker-1" daemon prio=5 tid=24 Runnable
              | state=R schedstat=( 9120044 1022 31 ) utm=1 stm=0 core=0 HZ=100
              at app.katari.library.LibraryCache.write(LibraryCache.kt:90)
              - locked <0x0e9a2b1c> (a java.lang.Object)
        """.trimIndent()
    }
}

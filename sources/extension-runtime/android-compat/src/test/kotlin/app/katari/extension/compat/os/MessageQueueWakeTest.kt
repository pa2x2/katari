package app.katari.extension.compat.os

import android.os.shadows.ShadowPausedMessageQueue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout

class MessageQueueWakeTest {
    @Test
    @Timeout(10)
    fun `a message posted just before its thread goes to sleep still wakes it`() {
        val queue = ShadowPausedMessageQueue.nativeInit()
        ShadowPausedMessageQueue.nativeWake(queue)
        ShadowPausedMessageQueue.nativePollOnce(queue, -1)
    }
}

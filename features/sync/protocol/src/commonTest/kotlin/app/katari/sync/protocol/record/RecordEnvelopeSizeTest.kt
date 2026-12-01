package app.katari.sync.protocol.record

import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.protocol.file.FileCategory
import app.katari.sync.protocol.file.FileReference
import app.katari.sync.protocol.push.PushRequest
import io.kotest.matchers.longs.shouldBeGreaterThanOrEqual
import io.kotest.matchers.shouldBe
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.jupiter.api.Test

class RecordEnvelopeSizeTest {

    @Test
    fun `no record takes more of a push than its bound, which is exact when every field is sent`() {
        // Every field away from its default, texts of one- and three-byte characters, lengths at varint boundaries
        val exact = RecordEnvelope(
            key = "k".repeat(127),
            kind = "✓".repeat(43),
            kindVersion = -1,
            basedOn = 16_384,
            changeId = "c".repeat(36),
            device = DeviceId(0x7f3a_19c4_02be_d551),
            deleted = true,
            payload = ByteArray(16_384) { it.toByte() },
            group = "g".repeat(128),
        )
        exact.encodedSizeAtMost() shouldBe pushed(exact)

        val beyond = exact.copy(
            key = "Kiryl's Pixel ✓ 🙂".repeat(40),
            kindVersion = 0,
            basedOn = Long.MAX_VALUE,
            deleted = false,
            payload = ByteArray(300_000),
            files = listOf(
                FileReference(FileCategory.COVER, "a".repeat(64), Long.MAX_VALUE),
                FileReference(FileCategory.entries.last(), "b".repeat(64), 0),
            ),
            group = "",
        )
        beyond.encodedSizeAtMost() shouldBeGreaterThanOrEqual pushed(beyond)
    }

    private fun pushed(envelope: RecordEnvelope): Long =
        ProtoBuf.encodeToByteArray(PushRequest.serializer(), PushRequest(listOf(envelope))).size.toLong()
}

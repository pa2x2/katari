package app.katari.text.recognition.runtime.selection

import app.katari.text.recognition.api.component.TextRecognitionComponentId
import app.katari.text.recognition.api.pipeline.TextRecognitionPipeline
import app.katari.text.recognition.api.pipeline.TextRecognitionPipelineSelection
import app.katari.text.recognition.api.pipeline.TextRecognitionPresetId
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class TextRecognitionSelectionCodecTest {

    @Test
    fun `stored selections keep their format, and unreadable values restore the default`() {
        val preset = TextRecognitionPipelineSelection.Preset(TextRecognitionPresetId("open-models.japanese-manga"))
        val custom = TextRecognitionPipelineSelection.Custom(
            TextRecognitionPipeline(
                detector = TextRecognitionComponentId("open-models.comic-text-and-bubble-detector"),
                recognizer = TextRecognitionComponentId("open-models.manga-ocr"),
            ),
        )
        val storedCustom = "staged:open-models.comic-text-and-bubble-detector:open-models.manga-ocr"

        TextRecognitionSelectionCodec.encode(preset) shouldBe "preset:open-models.japanese-manga"
        TextRecognitionSelectionCodec.decode("preset:open-models.japanese-manga") shouldBe preset
        TextRecognitionSelectionCodec.encode(custom) shouldBe storedCustom
        TextRecognitionSelectionCodec.decode(storedCustom) shouldBe custom
        TextRecognitionSelectionCodec.decode("staged:Not An Id:x") shouldBe null
        TextRecognitionSelectionCodec.decode("unknown:value") shouldBe null
    }
}

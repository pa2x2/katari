package app.katari.image.enhancement.provider.ondevice.upscaler

import app.katari.model.builder.architectures.upscaler.UpscalerFormat
import app.katari.model.engine.ncnn.NcnnModel

/** An upscaler's net and what it reads and writes. */
internal data class UpscalerNet(val format: UpscalerFormat, val model: NcnnModel)

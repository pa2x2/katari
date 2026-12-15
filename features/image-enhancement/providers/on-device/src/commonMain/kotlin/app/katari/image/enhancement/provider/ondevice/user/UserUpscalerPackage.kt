package app.katari.image.enhancement.provider.ondevice.user

import app.katari.image.enhancement.api.user.UserUpscalerDescription
import app.katari.image.enhancement.provider.ondevice.upscaler.UpscalerNet
import app.katari.model.builder.architectures.upscaler.UpscalerFormat
import app.katari.model.engine.ncnn.NcnnFileSection
import app.katari.model.engine.ncnn.NcnnModel
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException

/**
 * An added model as one file, so it is kept, synced and replaced whole: [MAGIC], the layout's [VERSION], the header's
 * length and the header ([Header], JSON), then the ncnn graph and the weights, which ncnn reads where they are.
 * Devices on other app versions read these files, so a change to the layout takes a new [VERSION], which older apps
 * skip, and the header only gains fields.
 */
internal class UserUpscalerPackage(val about: UserUpscalerDescription, val net: UpscalerNet) {
    @Serializable
    private class Header(val about: UserUpscalerDescription, val format: UpscalerFormat, val graphBytes: Long)

    companion object {
        /** The package in [file], or null when it is unreadable or of a layout this app doesn't know. */
        fun read(file: File): UserUpscalerPackage? = try {
            DataInputStream(file.inputStream().buffered()).use { input ->
                val magic = ByteArray(MAGIC.size).also(input::readFully)
                if (!magic.contentEquals(MAGIC) || input.readInt() != VERSION) return null
                val headerBytes = input.readInt()
                if (headerBytes !in 0..MAX_HEADER_BYTES) return null
                val header = json.decodeFromString(
                    Header.serializer(),
                    ByteArray(headerBytes).also(input::readFully).decodeToString(),
                )
                val graph = MAGIC.size + 2L * Int.SIZE_BYTES + headerBytes
                val weights = graph + header.graphBytes
                if (header.graphBytes <= 0 || weights >= file.length()) return null
                val model =
                    NcnnModel(NcnnFileSection(file, graph), NcnnFileSection(file, weights), halfPrecision = true)
                UserUpscalerPackage(header.about, UpscalerNet(header.format, model))
            }
        } catch (_: IOException) {
            null
        } catch (_: IllegalArgumentException) {
            // A header that isn't the JSON this layout names
            null
        }

        fun write(target: File, about: UserUpscalerDescription, format: UpscalerFormat, graph: File, weights: File) {
            val header = json.encodeToString(
                Header.serializer(),
                Header(about, format, graph.length()),
            ).encodeToByteArray()
            DataOutputStream(target.outputStream().buffered()).use { output ->
                output.write(MAGIC)
                output.writeInt(VERSION)
                output.writeInt(header.size)
                output.write(header)
                graph.inputStream().use { it.copyTo(output) }
                weights.inputStream().use { it.copyTo(output) }
            }
        }

        private val MAGIC = "KTUPSCL\n".encodeToByteArray()
        private const val VERSION = 1
        private const val MAX_HEADER_BYTES = 64 * 1024
        private val json = Json { ignoreUnknownKeys = true }
    }
}

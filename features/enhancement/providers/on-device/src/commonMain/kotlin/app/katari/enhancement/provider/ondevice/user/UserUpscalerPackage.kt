package app.katari.enhancement.provider.ondevice.user

import app.katari.enhancement.api.user.UserUpscalerDescription
import app.katari.enhancement.provider.ondevice.upscaler.UpscalerNet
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
 * An added upscaler as one file, so it is kept, synced and replaced whole: [MAGIC], the layout, the header's length and
 * the header (JSON), then the content. A net's layout ([NET]) holds the ncnn graph and the weights, which ncnn reads
 * where they are; a shader's ([SHADER]) holds its text. Devices on other app versions read these files, so a change to
 * a layout takes a new number, which older apps skip, and a header only gains fields.
 */
internal class UserUpscalerPackage(val about: UserUpscalerDescription, val content: Content) {
    sealed interface Content {
        class Net(val net: UpscalerNet) : Content

        class Shader(val text: String) : Content
    }

    @Serializable
    private class NetHeader(val about: UserUpscalerDescription, val format: UpscalerFormat, val graphBytes: Long)

    @Serializable
    private class ShaderHeader(val about: UserUpscalerDescription)

    companion object {
        /** The package in [file], or null when it is unreadable or of a layout this app doesn't know. */
        fun read(file: File): UserUpscalerPackage? = try {
            DataInputStream(file.inputStream().buffered()).use { input ->
                val magic = ByteArray(MAGIC.size).also(input::readFully)
                if (!magic.contentEquals(MAGIC)) return null
                val layout = input.readInt()
                val headerBytes = input.readInt()
                if (headerBytes !in 0..MAX_HEADER_BYTES) return null
                val header = ByteArray(headerBytes).also(input::readFully).decodeToString()
                val content = MAGIC.size + 2L * Int.SIZE_BYTES + headerBytes
                when (layout) {
                    NET -> readNet(file, json.decodeFromString(NetHeader.serializer(), header), content)
                    SHADER -> json.decodeFromString(ShaderHeader.serializer(), header).let {
                        UserUpscalerPackage(it.about, Content.Shader(input.readBytes().decodeToString()))
                    }
                    else -> null
                }
            }
        } catch (_: IOException) {
            null
        } catch (_: IllegalArgumentException) {
            // A header that isn't the JSON its layout names
            null
        }

        private fun readNet(file: File, header: NetHeader, graph: Long): UserUpscalerPackage? {
            val weights = graph + header.graphBytes
            if (header.graphBytes <= 0 || weights >= file.length()) return null
            val model = NcnnModel(NcnnFileSection(file, graph), NcnnFileSection(file, weights), halfPrecision = true)
            return UserUpscalerPackage(header.about, Content.Net(UpscalerNet(header.format, model)))
        }

        fun writeNet(target: File, about: UserUpscalerDescription, format: UpscalerFormat, graph: File, weights: File) {
            write(target, NET, json.encodeToString(NetHeader.serializer(), NetHeader(about, format, graph.length()))) {
                graph.inputStream().use { input -> input.copyTo(it) }
                weights.inputStream().use { input -> input.copyTo(it) }
            }
        }

        fun writeShader(target: File, about: UserUpscalerDescription, text: String) {
            write(target, SHADER, json.encodeToString(ShaderHeader.serializer(), ShaderHeader(about))) {
                it.write(text.encodeToByteArray())
            }
        }

        private fun write(target: File, layout: Int, header: String, content: (DataOutputStream) -> Unit) {
            val headerBytes = header.encodeToByteArray()
            DataOutputStream(target.outputStream().buffered()).use { output ->
                output.write(MAGIC)
                output.writeInt(layout)
                output.writeInt(headerBytes.size)
                output.write(headerBytes)
                content(output)
            }
        }

        private val MAGIC = "KTUPSCL\n".encodeToByteArray()
        private const val NET = 1
        private const val SHADER = 2
        private const val MAX_HEADER_BYTES = 64 * 1024
        private val json = Json { ignoreUnknownKeys = true }
    }
}

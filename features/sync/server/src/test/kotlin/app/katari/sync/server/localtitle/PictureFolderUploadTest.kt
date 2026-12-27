package app.katari.sync.server.localtitle

import app.katari.localtitle.chapter.PictureFolder
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.nio.file.Path
import kotlin.io.path.outputStream

class PictureFolderUploadTest {

    @Test
    fun `pictures added to a chapter keep its others and take the place of those with their names`(
        @TempDir directory: Path,
    ) {
        val chapter = directory.resolve("chapter")
        chapter.outputStream().use {
            PictureFolderUpload.pack(directory.upload("001.png" to "one", "002.png" to "two"), it, stored = null)
        }

        val now = ByteArrayOutputStream()
        PictureFolderUpload.pack(directory.upload("002.png" to "two again", "003.png" to "three"), now, chapter)

        val pictures = LinkedHashMap<String, String>()
        PictureFolder.unpack(now.toByteArray().inputStream()) { name, content ->
            pictures[name] = content.readBytes().decodeToString()
        }
        pictures shouldBe mapOf("001.png" to "one", "002.png" to "two again", "003.png" to "three")
    }

    /** As `packPictures` in `resources/web/editor/picture-folders.js` writes it. */
    private fun Path.upload(vararg pictures: Pair<String, String>): Path {
        val list = pictures.joinToString(",", "[", "]") { (name, text) -> """{"name":"$name","size":${text.length}}""" }
        return resolve("upload").also { upload ->
            DataOutputStream(upload.outputStream()).use { output ->
                output.writeInt(list.length)
                output.writeBytes(list)
                pictures.forEach { (_, text) -> output.writeBytes(text) }
            }
        }
    }
}

package app.katari.baselineprofile.library

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import java.io.ByteArrayOutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread

/**
 * Serves a drawn cover for each sample title over HTTP on the device itself, so the app loads covers the way it loads
 * any source's, through its HTTP client and image cache, without a network.
 */
internal class CoverServer : AutoCloseable {
    private val socket = ServerSocket(PORT, 16, InetAddress.getByName(HOST))
    private val covers = ConcurrentHashMap<Int, ByteArray>()

    init {
        thread(name = "cover-server", isDaemon = true) {
            while (!socket.isClosed) {
                val client = runCatching { socket.accept() }.getOrNull() ?: break
                thread(isDaemon = true) { client.use(::respond) }
            }
        }
    }

    override fun close() = socket.close()

    private fun respond(client: Socket) {
        val requestLine = client.getInputStream().bufferedReader().readLine().orEmpty()
        val index = Regex("""^GET /cover/(\d+)\.jpg """).find(requestLine)?.groupValues?.get(1)?.toIntOrNull()
        val output = client.getOutputStream()
        if (index == null) {
            output.write("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray())
            return
        }
        val body = covers.getOrPut(index) { draw(index) }
        output.write(
            "HTTP/1.1 200 OK\r\nContent-Type: image/jpeg\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n"
                .toByteArray(),
        )
        output.write(body)
        output.flush()
    }

    private fun draw(index: Int): ByteArray {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val hue = (index * 137.5f) % 360f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                0f,
                HEIGHT.toFloat(),
                Color.HSVToColor(floatArrayOf(hue, 0.55f, 0.85f)),
                Color.HSVToColor(floatArrayOf((hue + 40f) % 360f, 0.7f, 0.35f)),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), paint)
        paint.shader = null
        paint.color = Color.argb(90, 255, 255, 255)
        canvas.drawCircle(WIDTH * 0.7f, HEIGHT * 0.35f, WIDTH * (0.2f + index % 5 * 0.05f), paint)
        paint.color = Color.WHITE
        paint.textSize = 34f
        paint.isFakeBoldText = true
        SampleLibraryBackup.titles()[index].split(' ').forEachIndexed { line, word ->
            canvas.drawText(word, 24f, HEIGHT - 110f + line * 42f, paint)
        }
        return ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
            bitmap.recycle()
            out.toByteArray()
        }
    }

    companion object {
        // getLoopbackAddress() is ::1 on Android, so the server binds the address the covers name
        private const val HOST = "127.0.0.1"
        private const val PORT = 47_231
        private const val WIDTH = 300
        private const val HEIGHT = 420

        fun url(index: Int) = "http://$HOST:$PORT/cover/$index.jpg"
    }
}

package app.katari.video.engine.mpv.audio

/**
 * Tells its listener when the device the desktop plays its sound on goes away, as Android's "becoming noisy" does:
 * headphones unplugged, a Bluetooth or USB headset disconnected. mpv follows the desktop's default output and says
 * nothing when it changes, so the watch asks the system's sound service itself. Choosing another output, or plugging
 * headphones in, loses nothing. Each operating system's [app.katari.video.engine.mpv.system.MpvSystem] makes its own.
 */
internal interface AudioOutputWatch {
    fun start()

    fun release()
}

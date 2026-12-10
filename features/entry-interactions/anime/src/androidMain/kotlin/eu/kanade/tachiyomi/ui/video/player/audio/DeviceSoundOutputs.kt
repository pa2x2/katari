package eu.kanade.tachiyomi.ui.video.player.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.os.Build
import android.os.Handler
import android.os.Looper
import dev.icerock.moko.resources.StringResource
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import tachiyomi.i18n.*
import tachiyomi.i18n.context.stringResource

/**
 * The output Android plays media on, read again each time an output is connected or removed, and each time the app's
 * own playback changes, which includes its sound moving to another connected output, such as from the media output
 * picker. Android 13 says which output that is; before it, the output Android picks first among those connected
 * stands for it, an external one over the speaker.
 */
internal fun deviceSoundOutputs(context: Context, audioManager: AudioManager): Flow<SoundOutput> = callbackFlow {
    val devices = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            trySend(audioManager.mediaOutput(context))
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
            trySend(audioManager.mediaOutput(context))
        }
    }
    val playback = object : AudioManager.AudioPlaybackCallback() {
        override fun onPlaybackConfigChanged(configs: List<AudioPlaybackConfiguration>) {
            trySend(audioManager.mediaOutput(context))
        }
    }
    val handler = Handler(Looper.getMainLooper())
    // Called back at once with the devices already connected, which sends the output playing now
    audioManager.registerAudioDeviceCallback(devices, handler)
    audioManager.registerAudioPlaybackCallback(playback, handler)
    awaitClose {
        audioManager.unregisterAudioDeviceCallback(devices)
        audioManager.unregisterAudioPlaybackCallback(playback)
    }
}.distinctUntilChanged()

private fun AudioManager.mediaOutput(context: Context): SoundOutput {
    val device = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        getAudioDevicesForAttributes(MEDIA).firstOrNull()
    } else {
        getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            .filter { it.outputKind != null }
            .minByOrNull { it.outputKind?.ordinal ?: Int.MAX_VALUE }
    }
    val kind = device?.let { it.outputKind ?: SoundOutputKind.Other } ?: SoundOutputKind.Speaker
    val productName = device?.productName?.toString()?.trim()?.takeIf { kind.named && it.isNotEmpty() }
    return SoundOutput(
        key = productName?.let { "${kind.key}:$it" } ?: kind.key,
        name = productName ?: context.stringResource(kind.title),
    )
}

private val MEDIA = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build()

/**
 * The outputs told apart, in the order Android prefers them for media. A [named] kind keeps a timing for each device
 * by its product name, such as each pair of earbuds; the others, one for the kind, whose product name is the phone's.
 */
private enum class SoundOutputKind(val key: String, val title: StringResource, val named: Boolean) {
    Bluetooth("bluetooth", PlatformStrings.anime_sound_output_bluetooth, named = true),
    Wired("wired", PlatformStrings.anime_sound_output_wired, named = false),
    Usb("usb", PlatformStrings.anime_sound_output_usb, named = true),
    Hdmi("hdmi", PlatformStrings.anime_sound_output_hdmi, named = true),
    Other("other", PlatformStrings.anime_sound_output_other, named = true),
    Speaker("speaker", PlatformStrings.anime_sound_output_speaker, named = false),
}

// Null for the outputs media never plays on, such as the earpiece calls use
private val AudioDeviceInfo.outputKind: SoundOutputKind?
    get() = when (type) {
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        AudioDeviceInfo.TYPE_HEARING_AID,
        AudioDeviceInfo.TYPE_BLE_HEADSET,
        AudioDeviceInfo.TYPE_BLE_SPEAKER,
        AudioDeviceInfo.TYPE_BLE_BROADCAST,
        -> SoundOutputKind.Bluetooth
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_LINE_ANALOG,
        AudioDeviceInfo.TYPE_LINE_DIGITAL,
        AudioDeviceInfo.TYPE_AUX_LINE,
        -> SoundOutputKind.Wired
        AudioDeviceInfo.TYPE_USB_HEADSET,
        AudioDeviceInfo.TYPE_USB_DEVICE,
        AudioDeviceInfo.TYPE_USB_ACCESSORY,
        -> SoundOutputKind.Usb
        AudioDeviceInfo.TYPE_HDMI,
        AudioDeviceInfo.TYPE_HDMI_ARC,
        AudioDeviceInfo.TYPE_HDMI_EARC,
        -> SoundOutputKind.Hdmi
        AudioDeviceInfo.TYPE_DOCK,
        AudioDeviceInfo.TYPE_DOCK_ANALOG,
        AudioDeviceInfo.TYPE_IP,
        AudioDeviceInfo.TYPE_BUS,
        AudioDeviceInfo.TYPE_MULTICHANNEL_GROUP,
        -> SoundOutputKind.Other
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER_SAFE,
        -> SoundOutputKind.Speaker
        else -> null
    }

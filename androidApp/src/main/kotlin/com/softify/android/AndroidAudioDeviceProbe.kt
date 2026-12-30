package com.softify.android

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager

/**
 * Resolves the exact connected headphone/Bluetooth/speaker model name on Android (e.g. "Rockerz 421").
 */
object AndroidAudioDeviceProbe {
    fun activeOutputName(context: Context): String = runCatching {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val outputs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val preferred = outputs.firstOrNull { dev ->
            dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                dev.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                dev.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                dev.type == AudioDeviceInfo.TYPE_WIRED_HEADSET
        } ?: outputs.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
        preferred?.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Phone Speaker"
    }.getOrDefault("System Output")
}

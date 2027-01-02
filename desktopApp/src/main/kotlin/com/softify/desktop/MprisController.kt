package com.softify.desktop

import com.softify.core.model.Track
import com.softify.core.native.SoftifyNativeLibrary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlin.math.abs

data class MprisCallbacks(
    val onPlay: () -> Unit = {},
    val onPause: () -> Unit = {},
    val onPlayPause: () -> Unit = {},
    val onNext: () -> Unit = {},
    val onPrevious: () -> Unit = {},
    val onStop: () -> Unit = {},
    val onSeekOffsetMs: (Long) -> Unit = {},
    val onSetPositionMs: (Long) -> Unit = {},
    val onRaise: () -> Unit = {},
    val onQuit: () -> Unit = {},
)

/**
 * Full Linux MPRIS2 D-Bus controller backed by Rust `sfy-plat-linux` (`zbus`) via `libsoftify_capi.so`.
 * Registers `org.mpris.MediaPlayer2.softify` on the session bus for GNOME/KDE/Wayland media widgets,
 * `playerctl`, and Bluetooth headset keys. Gracefully no-ops when the session bus is unavailable.
 */
class MprisController(
    private val lib: SoftifyNativeLibrary? = SoftifyNativeLibrary.tryLoad(),
) {
    private val isLinux = System.getProperty("os.name").orEmpty().lowercase().contains("linux")
    private val json = Json { ignoreUnknownKeys = true }
    private val lock = Any()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile private var handle = if (isLinux) runCatching { lib?.sfy_mpris_start() }.getOrNull() else null
    @Volatile private var closed = false
    private var pollJob: Job? = null

    private var lastTrackId: String? = null
    private var lastStatus: String? = null
    private var lastArtUrl: String? = null
    private var lastPosMs: Long = -1L

    val isAvailable: Boolean
        get() = handle != null && !closed

    fun startCommandLoop(callbacks: MprisCallbacks) {
        synchronized(lock) {
            if (closed || handle == null || pollJob?.isActive == true) return
            pollJob = scope.launch {
                while (isActive && !closed) {
                    val cmdJson = pollCommandJson()
                    if (cmdJson != null) {
                        dispatchCommand(cmdJson, callbacks)
                        continue
                    }
                    delay(120L)
                }
            }
        }
    }

    fun publishNowPlaying(
        track: Track?,
        isPlaying: Boolean,
        positionMs: Long = 0L,
        durationMs: Long = track?.durationMs ?: 0L,
    ) {
        val status = when {
            track == null -> "Stopped"
            isPlaying -> "Playing"
            else -> "Paused"
        }
        val safePos = positionMs.coerceAtLeast(0L)
        val safeLen = durationMs.coerceAtLeast(0L)
        val art = track?.coverUrl.orEmpty()
        val tid = track?.id.orEmpty()
        val shouldPush = synchronized(lock) {
            val changed = tid != lastTrackId ||
                status != lastStatus ||
                art != lastArtUrl ||
                abs(safePos - lastPosMs) > 2_000L
            if (changed) {
                lastTrackId = tid
                lastStatus = status
                lastArtUrl = art
                lastPosMs = safePos
            }
            changed
        }
        if (!shouldPush) return

        val l = lib ?: return
        synchronized(lock) {
            val h = if (closed) null else handle
            if (h != null) {
                runCatching {
                    l.sfy_mpris_update(
                        h,
                        status,
                        track?.title.orEmpty(),
                        track?.artist.orEmpty(),
                        track?.album.orEmpty(),
                        art,
                        tid,
                        safeLen,
                        safePos,
                    )
                }
            }
        }
        System.getProperty("softify.mpris.log")?.let {
            if (track != null) {
                println("[MPRIS] $status: ${track.title} — ${track.artist}")
            }
        }
    }

    private fun pollCommandJson(): String? {
        val l = lib ?: return null
        return synchronized(lock) {
            val h = if (closed) null else handle
            if (h == null) return@synchronized null
            val ptr = runCatching { l.sfy_mpris_poll_command_json(h) }.getOrNull() ?: return@synchronized null
            try {
                ptr.getString(0)
            } catch (_: Throwable) {
                null
            } finally {
                runCatching { l.sfy_audio_free_string(ptr) }
            }
        }
    }

    private fun dispatchCommand(raw: String, cb: MprisCallbacks) {
        runCatching {
            val obj = json.parseToJsonElement(raw).jsonObject
            when (obj["cmd"]?.jsonPrimitive?.content) {
                "Play" -> cb.onPlay()
                "Pause" -> cb.onPause()
                "PlayPause" -> cb.onPlayPause()
                "Next" -> cb.onNext()
                "Previous" -> cb.onPrevious()
                "Stop" -> cb.onStop()
                "Raise" -> cb.onRaise()
                "Quit" -> cb.onQuit()
                "Seek" -> obj["offset_ms"]?.jsonPrimitive?.longOrNull?.let(cb.onSeekOffsetMs)
                "SetPosition" -> obj["position_ms"]?.jsonPrimitive?.longOrNull?.let(cb.onSetPositionMs)
            }
        }
    }

    fun close() {
        val h = synchronized(lock) {
            if (closed) return
            closed = true
            pollJob?.cancel()
            pollJob = null
            val cur = handle
            handle = null
            cur
        }
        scope.cancel()
        if (h != null) {
            runCatching { lib?.sfy_mpris_free(h) }
        }
    }
}

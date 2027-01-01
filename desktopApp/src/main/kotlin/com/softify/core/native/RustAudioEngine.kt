package com.softify.core.native

import com.softify.core.model.AudioLabConfig
import com.softify.core.model.StreamInfo
import com.sun.jna.Pointer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

enum class EngineStatus {
    STOPPED,
    BUFFERING,
    PLAYING,
    PAUSED,
    ERROR,
}

data class EngineSnapshot(
    val status: EngineStatus = EngineStatus.STOPPED,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val trackSeq: Long = 0L,
    val lastError: String? = null,
)

data class EngineTelemetry(
    val bpm: Float = 0f,
    val vocalPct: Int = 0,
    val beat: Float = 0f,
    val bitPerfect: Boolean = false,
)

/**
 * Single-source-of-truth Kotlin wrapper over Rust `sfy-audio` (`libsoftify_capi.so`).
 * Zero duplicate audio/DSP logic lives in Kotlin.
 */
class RustAudioEngine(
    private val lib: SoftifyNativeLibrary? = SoftifyNativeLibrary.tryLoad(),
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val handle: Pointer? = lib?.sfy_audio_init()
    private var pollJob: Job? = null
    @Volatile
    private var lastLoadCommandMs: Long = 0L

    private val _snapshot = MutableStateFlow(EngineSnapshot())
    val snapshot: StateFlow<EngineSnapshot> = _snapshot.asStateFlow()

    val isAvailable: Boolean
        get() = lib != null && handle != null

    fun loadAndPlay(stream: StreamInfo, durationMs: Long = 0L): Boolean {
        val h = handle ?: return false
        val l = lib ?: return false
        val hdrs = json.encodeToString(stream.headers)
        val rc = l.sfy_audio_load_url(h, stream.url, hdrs, codecHint(stream), durationMs)
        if (rc == 0) {
            lastLoadCommandMs = System.currentTimeMillis()
            _snapshot.value = EngineSnapshot(status = EngineStatus.BUFFERING, durationMs = durationMs)
            startPolling()
            return true
        }
        return false
    }

    fun queueNext(stream: StreamInfo, durationMs: Long = 0L): Boolean {
        val h = handle ?: return false
        val l = lib ?: return false
        val hdrs = json.encodeToString(stream.headers)
        return l.sfy_audio_queue_next_url(h, stream.url, hdrs, codecHint(stream), durationMs) == 0
    }

    fun clearNext() {
        val h = handle ?: return
        lib?.sfy_audio_clear_next(h)
    }

    fun pause() {
        val h = handle ?: return
        lib?.sfy_audio_pause(h)
    }

    fun resume() {
        val h = handle ?: return
        lib?.sfy_audio_resume(h)
        startPolling()
    }

    fun stop() {
        pollJob?.cancel()
        val h = handle ?: return
        lib?.sfy_audio_stop(h)
        _snapshot.value = EngineSnapshot(status = EngineStatus.STOPPED)
    }

    fun seek(positionMs: Long) {
        val h = handle ?: return
        lib?.sfy_audio_seek(h, positionMs.coerceAtLeast(0L))
    }

    fun setVolume(volume: Float) {
        val h = handle ?: return
        lib?.sfy_audio_set_volume(h, volume.coerceIn(0f, 1f))
    }

    fun applyAudioLab(cfg: AudioLabConfig) {
        val h = handle ?: return
        val l = lib ?: return
        val effectiveEqEnabled = cfg.eqEnabled || cfg.dolbyAtmosEnabled
        val bands14 = mapEq10To14(
            bands10 = if (cfg.eqEnabled) cfg.eqBandsDb else List(10) { 0f },
            dolbyAtmos = cfg.dolbyAtmosEnabled,
        )
        val effectiveWidthPct = if (cfg.dolbyAtmosEnabled) {
            cfg.spatialWidthPct.coerceAtLeast(72).coerceIn(0, 100)
        } else {
            cfg.spatialWidthPct.coerceIn(0, 100)
        }
        val effectiveWidening = cfg.widening3dEnabled || cfg.dolbyAtmosEnabled
        l.sfy_audio_set_eq_enabled(h, effectiveEqEnabled)
        l.sfy_audio_set_eq_bands(h, bands14, bands14.size.toLong(), cfg.preampDb)
        val effectiveReverbRoom = if (cfg.reverbRoomPct in 0..100) cfg.reverbRoomPct else cfg.reverbPreset.roomPct
        val effectiveReverbDamp = if (cfg.reverbDampPct in 0..100) cfg.reverbDampPct else cfg.reverbPreset.dampPct
        l.sfy_audio_set_spatial_config(
            h,
            effectiveWidening,
            effectiveWidthPct,
            cfg.eightDEnabled,
            cfg.eightDSpeedHz.coerceIn(0.05f, 0.8f),
            cfg.eightDPreset.depthPct,
            cfg.reverbEnabled,
            cfg.reverbMixPct.coerceIn(0, 100),
            effectiveReverbRoom,
            effectiveReverbDamp,
            cfg.monoEnabled,
        )
        l.sfy_audio_set_lab_config(
            h,
            cfg.bitPerfect,
            cfg.preampDb,
            cfg.loudnessContour || cfg.dolbyAtmosEnabled,
            cfg.loudnessNorm,
            cfg.crossfeedEnabled,
            cfg.crossfeedPct,
            cfg.pitchSemitones,
        )
        l.sfy_audio_set_vocal_separator(
            h,
            cfg.vocalMode,
            cfg.vocalLevelPct,
            cfg.instrumentalLevelPct,
        )
        l.sfy_audio_set_mix_config(h, cfg.gapless, cfg.crossfadeMs)
    }

    fun readTelemetry(): EngineTelemetry? {
        val h = handle ?: return null
        val l = lib ?: return null
        val ptr = l.sfy_audio_get_telemetry_json(h) ?: return null
        return try {
            val raw = ptr.getString(0)
            val obj = json.parseToJsonElement(raw).jsonObject
            EngineTelemetry(
                bpm = obj["bpm"]?.jsonPrimitive?.content?.toFloatOrNull() ?: 0f,
                vocalPct = ((obj["vocal"]?.jsonPrimitive?.content?.toFloatOrNull() ?: 0f) * 100f).toInt().coerceIn(0, 100),
                beat = obj["beat"]?.jsonPrimitive?.content?.toFloatOrNull() ?: 0f,
                bitPerfect = obj["bit_perfect"]?.jsonPrimitive?.content == "true",
            )
        } catch (_: Throwable) {
            null
        } finally {
            l.sfy_audio_free_string(ptr)
        }
    }

    fun matchTrackScore(
        targetTitle: String,
        targetArtist: String,
        targetDurMs: Long,
        targetAlbum: String = "",
        candTitle: String,
        candArtist: String,
        candDurMs: Long,
        candAlbum: String = "",
    ): Float {
        return lib?.sfy_match_track_score(
            targetTitle, targetArtist, targetDurMs, targetAlbum, "",
            candTitle, candArtist, candDurMs, candAlbum, "",
        ) ?: 0f
    }

    private fun startPolling() {
        if (pollJob?.isActive == true) return
        pollJob = scope.launch {
            while (isActive) {
                val snap = readSnapshot()
                if (snap != null) {
                    val sinceLoad = System.currentTimeMillis() - lastLoadCommandMs
                    // Ignore stale STOPPED/ERROR snapshots immediately after async LoadAndPlay dispatch
                    // before the Tokio worker updates the watch channel to Buffering/Playing.
                    val isStaleAfterLoad =
                        sinceLoad in 0..1_500L && (snap.status == EngineStatus.STOPPED || snap.status == EngineStatus.ERROR)
                    if (!isStaleAfterLoad) {
                        _snapshot.value = snap
                        if (snap.status == EngineStatus.STOPPED || snap.status == EngineStatus.ERROR) {
                            break
                        }
                    }
                }
                delay(250L)
            }
        }
    }

    private fun readSnapshot(): EngineSnapshot? {
        val h = handle ?: return null
        val l = lib ?: return null
        val ptr = l.sfy_audio_get_snapshot_json(h) ?: return null
        return try {
            val raw = ptr.getString(0)
            val obj = json.parseToJsonElement(raw).jsonObject
            val status = when (obj["status"]?.jsonPrimitive?.content) {
                "Playing" -> EngineStatus.PLAYING
                "Buffering" -> EngineStatus.BUFFERING
                "Paused" -> EngineStatus.PAUSED
                "Error" -> EngineStatus.ERROR
                else -> EngineStatus.STOPPED
            }
            EngineSnapshot(
                status = status,
                positionMs = obj["position_ms"]?.jsonPrimitive?.longOrNull ?: 0L,
                durationMs = obj["duration_ms"]?.jsonPrimitive?.longOrNull ?: 0L,
                trackSeq = obj["track_seq"]?.jsonPrimitive?.longOrNull ?: 0L,
                lastError = obj["last_error"]?.jsonPrimitive?.content,
            )
        } catch (_: Throwable) {
            null
        } finally {
            l.sfy_audio_free_string(ptr)
        }
    }

    private fun codecHint(stream: StreamInfo): String {
        val c = stream.codec.lowercase()
        val ct = stream.container.lowercase()
        return when {
            c.contains("flac") || ct.contains("flac") -> "flac"
            c.contains("opus") || ct.contains("webm") -> "opus"
            c.contains("mp3") || ct.contains("mp3") -> "mp3"
            c.contains("ogg") || ct.contains("ogg") -> "ogg"
            c.contains("wav") || ct.contains("wav") -> "wav"
            else -> "aac"
        }
    }

    fun close() {
        pollJob?.cancel()
        val h = handle ?: return
        lib?.sfy_audio_free(h)
    }

    companion object {
        // Kotlin UI 10-band centers (Hz)
        private val EQ_10_FREQS = doubleArrayOf(31.0, 62.0, 125.0, 250.0, 500.0, 1000.0, 2000.0, 4000.0, 8000.0, 16000.0)
        // Rust `sfy-dsp` 14-band centers (Hz)
        val EQ_14_FREQS = doubleArrayOf(
            32.0, 64.0, 125.0, 250.0, 500.0, 1000.0, 2000.0, 3000.0, 4000.0, 6000.0, 8000.0, 10000.0, 12000.0, 16000.0,
        )
        // Psychoacoustic Dolby Atmos contour (warm sub-bass + crisp air, slight mid dip)
        private val DOLBY_ATMOS_CURVE_14 = floatArrayOf(
            1.8f, 2.5f, 1.2f, 0.2f, -0.4f, -0.8f, 0.0f, 0.5f, 0.9f, 1.4f, 1.9f, 2.4f, 2.8f, 2.8f,
        )

        fun mapEq10To14(bands10: List<Float>, dolbyAtmos: Boolean = false): FloatArray {
            val src = DoubleArray(10) { i -> bands10.getOrElse(i) { 0f }.toDouble().coerceIn(-12.0, 12.0) }
            val logSrc = DoubleArray(10) { i -> kotlin.math.ln(EQ_10_FREQS[i]) }
            return FloatArray(14) { outIdx ->
                val f = EQ_14_FREQS[outIdx]
                val lf = kotlin.math.ln(f)
                val baseDb = when {
                    lf <= logSrc[0] -> src[0]
                    lf >= logSrc[9] -> src[9]
                    else -> {
                        var hi = 1
                        while (hi < 9 && logSrc[hi] < lf) hi++
                        val lo = hi - 1
                        val t = (lf - logSrc[lo]) / (logSrc[hi] - logSrc[lo])
                        src[lo] + (src[hi] - src[lo]) * t
                    }
                }.toFloat()
                val total = if (dolbyAtmos) baseDb + DOLBY_ATMOS_CURVE_14[outIdx] else baseDb
                total.coerceIn(-12f, 12f)
            }
        }
    }
}

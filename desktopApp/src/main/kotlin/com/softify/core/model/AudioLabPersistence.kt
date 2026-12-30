package com.softify.core.model

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object AudioLabPersistence {
    private val json = Json { ignoreUnknownKeys = true }

    fun encode(config: AudioLabConfig): String = json.encodeToString(config)

    fun decode(raw: String?): AudioLabConfig {
        if (raw.isNullOrBlank()) return AudioLabConfig()
        return runCatching {
            val parsed = json.decodeFromString<AudioLabConfig>(raw)
            parsed.copy(
                eqBandsDb = List(10) { i -> parsed.eqBandsDb.getOrElse(i) { 0f }.coerceIn(-12f, 12f) },
                reverbMixPct = parsed.reverbMixPct.coerceIn(0, 100),
                eightDSpeedHz = parsed.eightDSpeedHz.coerceIn(0.05f, 0.8f),
                spatialWidthPct = parsed.spatialWidthPct.coerceIn(0, 100),
                crossfeedPct = parsed.crossfeedPct.coerceIn(0, 100),
                pitchSemitones = parsed.pitchSemitones.coerceIn(-12f, 12f),
                crossfadeMs = parsed.crossfadeMs.coerceIn(0, 20_000),
            )
        }.getOrDefault(AudioLabConfig())
    }
}

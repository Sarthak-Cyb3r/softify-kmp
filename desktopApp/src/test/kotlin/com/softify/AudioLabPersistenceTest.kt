package com.softify

import com.softify.core.model.AudioLabConfig
import com.softify.core.model.AudioLabPersistence
import com.softify.core.model.EightDPreset
import com.softify.core.model.ReverbPreset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AudioLabPersistenceTest {
    @Test
    fun roundtripPreservesAllAudioLabFields() {
        val cfg = AudioLabConfig(
            eqEnabled = true,
            eqBandsDb = listOf(4f, 3f, 1f, 0f, -1f, 1f, 2f, 3f, 4f, 5f),
            widening3dEnabled = true,
            spatialWidthPct = 85,
            eightDEnabled = true,
            eightDPreset = EightDPreset.EXTREME,
            eightDSpeedHz = 0.28f,
            dolbyAtmosEnabled = true,
            reverbEnabled = true,
            reverbPreset = ReverbPreset.HALL,
            reverbMixPct = 62,
            crossfadeMs = 6000,
            crossfeedEnabled = true,
            crossfeedPct = 40,
            pitchSemitones = -2f,
        )
        val decoded = AudioLabPersistence.decode(AudioLabPersistence.encode(cfg))
        assertEquals(cfg, decoded)
    }

    @Test
    fun clampsOutOfRangeValuesAndFallsBackOnCorruptJson() {
        val raw = """{"eqBandsDb":[50,-99],"reverbMixPct":999,"eightDSpeedHz":5.0,"spatialWidthPct":-10,"pitchSemitones":25,"crossfadeMs":-100}"""
        val decoded = AudioLabPersistence.decode(raw)
        assertEquals(10, decoded.eqBandsDb.size)
        assertEquals(12f, decoded.eqBandsDb[0])
        assertEquals(-12f, decoded.eqBandsDb[1])
        assertEquals(100, decoded.reverbMixPct)
        assertEquals(0.8f, decoded.eightDSpeedHz)
        assertEquals(0, decoded.spatialWidthPct)
        assertEquals(12f, decoded.pitchSemitones)
        assertEquals(0, decoded.crossfadeMs)

        val fallback = AudioLabPersistence.decode("{broken")
        assertTrue(fallback.eqEnabled)
        assertEquals(AudioLabConfig(), fallback)
    }
}

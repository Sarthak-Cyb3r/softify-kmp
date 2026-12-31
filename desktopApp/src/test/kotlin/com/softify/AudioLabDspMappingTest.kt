package com.softify

import com.softify.core.native.RustAudioEngine
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AudioLabDspMappingTest {
    @Test
    fun maps10BandEqAccuratelyOnto14RustBands() {
        // Boost ONLY 8 kHz (index 8) by +6 dB and 16 kHz (index 9) by +9 dB
        val bands10 = listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 6f, 9f)
        val out14 = RustAudioEngine.mapEq10To14(bands10, dolbyAtmos = false)

        assertEquals(14, out14.size)
        // Low/mid bands stay flat
        assertEquals(0f, out14[0], 0.01f) // 32 Hz
        assertEquals(0f, out14[8], 0.01f) // 4 kHz (used to be wrongly hit by 8 kHz!)
        // 8 kHz hits index 10 accurately
        assertTrue(abs(out14[10] - 6f) < 0.05f, "expected 8kHz=6dB, got ${out14[10]}")
        // 10k/12k interpolated smoothly between 6 and 9
        assertTrue(out14[11] > 6.5f && out14[11] < 8.5f, "expected 10kHz interpolated, got ${out14[11]}")
        assertTrue(out14[12] > out14[11] && out14[12] < 9f, "expected 12kHz interpolated, got ${out14[12]}")
        // 16 kHz hits index 13 accurately
        assertTrue(abs(out14[13] - 9f) < 0.05f, "expected 16kHz=9dB, got ${out14[13]}")
    }

    @Test
    fun dolbyAtmosAddsWarmthAndAirAndClampsSafely() {
        val flat = List(10) { 0f }
        val off = RustAudioEngine.mapEq10To14(flat, dolbyAtmos = false)
        val on = RustAudioEngine.mapEq10To14(flat, dolbyAtmos = true)

        assertTrue(off.all { it == 0f })
        assertTrue(on[1] > 2.0f, "expected sub-bass warmth at 64Hz")
        assertTrue(on[13] > 2.0f, "expected air lift at 16kHz")
        assertTrue(on.all { it in -12f..12f })

        val extreme = List(10) { 12f }
        val clamped = RustAudioEngine.mapEq10To14(extreme, dolbyAtmos = true)
        assertTrue(clamped.all { it <= 12f })
    }
}

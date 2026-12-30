package com.softify

import com.softify.core.network.HttpClientFactory
import com.softify.data.autoeq.AutoEqService
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AutoEqParserTest {
    @Test
    fun mapsParametricFiltersTo10ClampedIsoBands() {
        val http = HttpClientFactory.create()
        try {
            val service = AutoEqService(http)
            val txt = """
                Preamp: -6.0 dB
                Filter 1: ON PK Fc 63 Hz Gain +18.0 dB Q 1.0
                Filter 2: ON PK Fc 1000 Hz Gain -5.0 dB Q 1.4
                Filter 3: ON PK Fc 16000 Hz Gain +4.0 dB Q 0.7
            """.trimIndent()
            val bands = service.parseParametricEqTo10Band(txt)
            assertEquals(10, bands.size)
            assertTrue(bands.all { it in -12f..12f })
            // 63Hz (index 1) clamped at +12 dB
            assertEquals(12f, bands[1])
            // 1kHz (index 5) attenuated near -5 dB
            assertTrue(bands[5] < -4f)
            // 16kHz (index 9) boosted near +4 dB
            assertTrue(bands[9] > 3f)
        } finally {
            http.close()
        }
    }

    @Test
    fun malformedTextProducesFlatZeroBands() {
        val http = HttpClientFactory.create()
        try {
            val service = AutoEqService(http)
            val bands = service.parseParametricEqTo10Band("garbage without filters\n12345")
            assertEquals(List(10) { 0f }, bands)
        } finally {
            http.close()
        }
    }
}

package com.softify

import com.softify.core.model.AudioLabConfig
import com.softify.core.model.EightDPreset
import com.softify.core.model.EqualizerPresets
import com.softify.core.model.ReverbPreset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MochyCrossmixAndEqTest {
    @Test
    fun allEqualizerPresetsHaveTenClampedBands() {
        val expectedNames = setOf(
            "Flat",
            "Bass Boost",
            "Vocal",
            "V-Shape",
            "Late Night",
            "Acoustic",
            "Electronic",
            "Rock",
        )
        assertEquals(expectedNames, EqualizerPresets.presets.map { it.name }.toSet())
        assertEquals(10, EqualizerPresets.bandLabels.size)

        for (preset in EqualizerPresets.presets) {
            assertEquals(10, preset.bandsDb.size, "Preset ${preset.name} must have 10 bands")
            assertTrue(preset.description.isNotBlank(), "Preset ${preset.name} must have a description")
            for (gain in preset.bandsDb) {
                assertTrue(gain.isFinite() && gain in -12f..12f, "Band gain $gain out of bounds in ${preset.name}")
            }
        }
    }

    @Test
    fun offlineAutoEqProfilesHaveSixValidTenBandEntries() {
        val profiles = EqualizerPresets.offlineAutoEqProfiles
        assertEquals(6, profiles.size)
        assertEquals(6, profiles.map { it.name }.toSet().size)

        for (profile in profiles) {
            assertTrue(profile.name.isNotBlank() && profile.brand.isNotBlank() && profile.formFactor.isNotBlank())
            assertEquals(10, profile.bandsDb.size, "AutoEq profile ${profile.name} must have 10 bands")
            for (gain in profile.bandsDb) {
                assertTrue(gain.isFinite() && gain in -12f..12f, "AutoEq gain $gain out of bounds in ${profile.name}")
            }
        }
    }

    @Test
    fun findPresetByNameIsCaseInsensitive() {
        assertNotNull(EqualizerPresets.findByName("bass boost"))
        assertEquals("V-Shape", EqualizerPresets.findByName("v-shape")?.name)
        assertNull(EqualizerPresets.findByName("nonexistent-preset"))
    }

    @Test
    fun allEightReverbPresetsHaveValidBounds() {
        assertEquals(8, ReverbPreset.entries.size)
        for (preset in ReverbPreset.entries) {
            assertTrue(preset.mixPct in 0..100, "${preset.name} mixPct out of range")
            assertTrue(preset.roomPct in 0..100, "${preset.name} roomPct out of range")
            assertTrue(preset.dampPct in 0..100, "${preset.name} dampPct out of range")
        }
    }

    @Test
    fun allThreeEightDPresetsHaveValidSpeedAndDepth() {
        assertEquals(3, EightDPreset.entries.size)
        for (preset in EightDPreset.entries) {
            assertTrue(preset.speedHz in 0.05f..0.8f, "${preset.name} speedHz out of range")
            assertTrue(preset.depthPct in 0..100, "${preset.name} depthPct out of range")
        }
    }

    @Test
    fun audioLabConfigDefaultsAreValid() {
        val defaults = AudioLabConfig()
        assertEquals(10, defaults.eqBandsDb.size)
        assertTrue(defaults.eqBandsDb.all { it == 0f })
        assertTrue(defaults.preampDb in -12f..12f)
        assertTrue(defaults.spatialWidthPct in 0..100)
        assertTrue(defaults.eightDSpeedHz in 0.05f..0.8f)
        assertTrue(defaults.reverbMixPct in 0..100)
        assertTrue(defaults.crossfeedPct in 0..100)
        assertTrue(defaults.pitchSemitones in -12f..12f)
        assertTrue(defaults.crossfadeMs >= 0)
        assertTrue(defaults.vocalLevelPct in 0..200)
        assertTrue(defaults.instrumentalLevelPct in 0..200)
        assertTrue(defaults.eqEnabled)
        assertTrue(defaults.gapless)
        assertEquals(false, defaults.bitPerfect)
    }
}

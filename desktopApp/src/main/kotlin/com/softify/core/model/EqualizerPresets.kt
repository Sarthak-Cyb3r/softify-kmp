package com.softify.core.model

/**
 * Curated 10-band EQ presets and offline headphone AutoEq fallback profiles.
 * Band centers (Hz): 31, 63, 125, 250, 500, 1k, 2k, 4k, 8k, 16k.
 */
data class EqPreset(
    val name: String,
    val description: String,
    val bandsDb: List<Float>,
)

data class HeadphoneAutoEqProfile(
    val name: String,
    val brand: String,
    val formFactor: String,
    val bandsDb: List<Float>,
)

object EqualizerPresets {
    val bandLabels: List<String> = listOf("31", "63", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")

    private fun clampBands(values: List<Float>): List<Float> =
        values.map { it.coerceIn(-12f, 12f) }

    val presets: List<EqPreset> = listOf(
        EqPreset(
            name = "Flat",
            description = "Uncolored reference response",
            bandsDb = clampBands(listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
        ),
        EqPreset(
            name = "Bass Boost",
            description = "Deep sub-bass lift with warm punch",
            bandsDb = clampBands(listOf(6f, 5f, 3.5f, 1.5f, 0f, -0.5f, 0f, 0.5f, 1f, 1f)),
        ),
        EqPreset(
            name = "Vocal",
            description = "Forward midrange for crisp voices",
            bandsDb = clampBands(listOf(-2f, -1.5f, -0.5f, 1f, 2.5f, 4f, 3.5f, 2f, 0f, -1f)),
        ),
        EqPreset(
            name = "V-Shape",
            description = "Elevated lows and sparkling highs",
            bandsDb = clampBands(listOf(5f, 4f, 1.5f, -1f, -2.5f, -2f, 0f, 2.5f, 4.5f, 5f)),
        ),
        EqPreset(
            name = "Late Night",
            description = "Gentle low-volume contour",
            bandsDb = clampBands(listOf(3.5f, 2.5f, 1f, 0f, 0.5f, 1f, 1f, 0f, -1.5f, -2.5f)),
        ),
        EqPreset(
            name = "Acoustic",
            description = "Natural timber and open air",
            bandsDb = clampBands(listOf(1.5f, 1f, 0.5f, 0f, 1f, 1.5f, 2.5f, 2f, 3f, 2.5f)),
        ),
        EqPreset(
            name = "Electronic",
            description = "Tight sub impact and airy synth sheen",
            bandsDb = clampBands(listOf(5.5f, 4.5f, 2f, 0f, -1.5f, 0f, 1.5f, 3f, 4f, 4.5f)),
        ),
        EqPreset(
            name = "Rock",
            description = "Punchy drums and biting guitars",
            bandsDb = clampBands(listOf(4f, 3f, 1.5f, -0.5f, -1f, 0.5f, 2.5f, 3.5f, 3.5f, 2.5f)),
        ),
    )

    /**
     * Six curated offline headphone AutoEq fallback curves (Harman-inspired corrections)
     * used when the live GitHub AutoEq index is unreachable.
     */
    val offlineAutoEqProfiles: List<HeadphoneAutoEqProfile> = listOf(
        HeadphoneAutoEqProfile(
            name = "Sony WH-1000XM5",
            brand = "Sony",
            formFactor = "Over-Ear ANC",
            bandsDb = clampBands(listOf(-2.5f, -3.5f, -2.5f, -1.5f, 0f, 1f, 2.5f, 3f, 1.5f, 0f)),
        ),
        HeadphoneAutoEqProfile(
            name = "Sennheiser HD 600",
            brand = "Sennheiser",
            formFactor = "Over-Ear Open",
            bandsDb = clampBands(listOf(5f, 3.5f, 1.5f, -0.5f, -0.5f, 0f, -1f, -1.5f, 0f, 1.5f)),
        ),
        HeadphoneAutoEqProfile(
            name = "Audio-Technica ATH-M50x",
            brand = "Audio-Technica",
            formFactor = "Over-Ear Closed",
            bandsDb = clampBands(listOf(-1f, -2f, -1.5f, 0.5f, 1.5f, 1f, 0f, -2f, -1f, 1f)),
        ),
        HeadphoneAutoEqProfile(
            name = "Apple AirPods Pro 2",
            brand = "Apple",
            formFactor = "TWS In-Ear",
            bandsDb = clampBands(listOf(1.5f, 0.5f, -0.5f, -1f, 0f, 0.5f, 1.5f, 2f, 1f, 2.5f)),
        ),
        HeadphoneAutoEqProfile(
            name = "Beyerdynamic DT 770 Pro",
            brand = "Beyerdynamic",
            formFactor = "Over-Ear Closed",
            bandsDb = clampBands(listOf(1f, 0f, -1f, 1.5f, 1f, 0.5f, 1.5f, -1f, -4.5f, -2f)),
        ),
        HeadphoneAutoEqProfile(
            name = "Moondrop Chu II",
            brand = "Moondrop",
            formFactor = "IEM",
            bandsDb = clampBands(listOf(0.5f, -0.5f, -1f, -0.5f, 0.5f, 0.5f, -0.5f, -1f, 1.5f, 2f)),
        ),
    )

    fun findByName(name: String): EqPreset? =
        presets.firstOrNull { it.name.equals(name, ignoreCase = true) }
}

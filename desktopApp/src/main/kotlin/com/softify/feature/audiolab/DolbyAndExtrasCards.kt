package com.softify.feature.audiolab

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.softify.core.design.AudioLabPalette
import com.softify.core.model.AudioLabConfig
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private val CROSSFEED_PRESETS = listOf(
    "Light 20%" to 20,
    "Natural 35%" to 35,
    "Strong 50%" to 50,
)

private val VOCAL_MODES = listOf(
    0 to "Off",
    1 to "Karaoke",
    2 to "Vocals",
    3 to "Custom",
)

/**
 * 3D Sims cube visualizer, Dolby Atmos Surround, BS2B Crossfeed, Loudness, Pitch Shift & Vocal Separator cards.
 */
@Composable
fun ThreeDSimsCubeCanvas(
    enabled: Boolean,
    widthPct: Int,
    modifier: Modifier = Modifier.fillMaxWidth().height(110.dp),
) {
    val transition = rememberInfiniteTransition(label = "three_d_sims_cube")
    val animYaw by transition.animateFloat(
        initialValue = -0.18f,
        targetValue = 0.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "cube_yaw",
    )
    val animPulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "cube_pulse",
    )

    val yaw = if (enabled) animYaw else 0f
    val pulse = if (enabled) animPulse else 0f

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val boxW = min(w * 0.50f, 170f)
        val boxH = min(h * 0.54f, 68f)
        val boxD = boxW * 0.42f

        val cosY = cos(yaw)
        val sinY = sin(yaw)
        val pitchOffset = 0.16f

        fun project(x: Float, y: Float, z: Float): Offset {
            val rx = x * cosY - z * sinY
            val rz = x * sinY + z * cosY
            val ry = y + rz * pitchOffset
            val perspective = 1f / (1f + rz / (boxW * 3.1f))
            return Offset(cx + rx * perspective, cy + ry * perspective)
        }

        val hw = boxW / 2f
        val hh = boxH / 2f
        val hd = boxD / 2f

        // 3D room wireframe vertices
        val flt = project(-hw, -hh, -hd)
        val frt = project(hw, -hh, -hd)
        val frb = project(hw, hh, -hd)
        val flb = project(-hw, hh, -hd)

        val blt = project(-hw, -hh, hd)
        val brt = project(hw, -hh, hd)
        val brb = project(hw, hh, hd)
        val blb = project(-hw, hh, hd)

        val stroke = if (enabled) Color(0x66FFFFFF) else Color(0x28FFFFFF)
        val backStroke = if (enabled) Color(0x38FFFFFF) else Color(0x18FFFFFF)
        val dropStroke = if (enabled) Color(0x26FFFFFF) else Color(0x12FFFFFF)

        // Back face
        listOf(blt to brt, brt to brb, brb to blb, blb to blt).forEach { (a, b) ->
            drawLine(backStroke, a, b, strokeWidth = 1.1f)
        }
        // Depth edges & front face
        listOf(
            flt to blt, frt to brt, frb to brb, flb to blb,
            flt to frt, frt to frb, frb to flb, flb to flt,
        ).forEach { (a, b) ->
            drawLine(stroke, a, b, strokeWidth = 1.4f)
        }

        val spread = (widthPct.coerceIn(0, 100) / 100f).coerceAtLeast(0.25f)
        val alpha = if (enabled) 1f else 0.4f
        val nodePulse = 1f + pulse * 0.28f

        data class SpatialNode(val x: Float, val y: Float, val z: Float, val color: Color, val radius: Float)

        val driftY = if (enabled) sin(pulse * Math.PI.toFloat()) * 3.5f else 0f
        val nodes = listOf(
            SpatialNode(-hw * 0.62f * spread, -hh * 0.15f + driftY, -hd * 0.22f, Color(0xFF38BDF8), 5.0f),
            SpatialNode(hw * 0.56f * spread, -hh * 0.20f - driftY * 0.7f, hd * 0.24f, Color(0xFF4ADE80), 5.0f),
            SpatialNode(-hw * 0.26f * spread, hh * 0.34f - driftY * 0.5f, hd * 0.30f, Color(0xFFFACC15), 4.8f),
            SpatialNode(hw * 0.24f * spread, -hh * 0.48f + driftY * 0.6f, -hd * 0.30f, Color(0xFFF472B6), 4.8f),
            SpatialNode(-hw * 0.08f, -hh * 0.36f - driftY * 0.4f, hd * 0.18f, Color(0xFFC084FC), 4.4f),
            SpatialNode(0f, 0f, 0f, Color.White, 5.8f),
        )

        nodes.forEach { n ->
            val p = project(n.x, n.y, n.z)
            val floor = project(n.x, hh, n.z)
            drawLine(dropStroke, p, floor, strokeWidth = 0.9f)
            drawCircle(n.color.copy(alpha = 0.18f * alpha), radius = n.radius * 0.9f, center = floor)
            drawCircle(n.color.copy(alpha = 0.24f * alpha), radius = n.radius * 2.0f * nodePulse, center = p)
            drawCircle(n.color.copy(alpha = alpha), radius = n.radius, center = p)
        }
    }
}

@Composable
fun DolbyAndExtrasCards(
    config: AudioLabConfig,
    onConfigChange: (AudioLabConfig) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Dolby Atmos Surround
        LabCard(
            title = "Dolby Atmos Surround",
            subtitle = "Deep bass warmth & crisp airy stage",
            checked = config.dolbyAtmosEnabled,
            onToggle = { enabled ->
                onConfigChange(
                    config.copy(
                        dolbyAtmosEnabled = enabled,
                        widening3dEnabled = enabled || config.widening3dEnabled,
                        loudnessContour = enabled || config.loudnessContour,
                        crossfeedEnabled = enabled || config.crossfeedEnabled,
                    ),
                )
            },
        )

        // BS2B Headphone Crossfeed
        LabCard(
            title = "BS2B Crossfeed",
            subtitle = "Natural speaker-like imaging for headphones",
            checked = config.crossfeedEnabled,
            onToggle = { onConfigChange(config.copy(crossfeedEnabled = it)) },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(AudioLabPalette.WellRadius))
                    .background(AudioLabPalette.Well)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CROSSFEED_PRESETS.forEach { (label, pct) ->
                        val active = config.crossfeedPct == pct
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(50))
                                .background(if (active) AudioLabPalette.PillActiveBg else Color(0xFF28282D))
                                .clickable {
                                    onConfigChange(config.copy(crossfeedEnabled = true, crossfeedPct = pct))
                                }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                color = if (active) AudioLabPalette.PillActiveFg else AudioLabPalette.PillInactiveFg,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Blend", color = Color(0xFF8E8E93), fontSize = 12.sp)
                    Text("${config.crossfeedPct}%", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                Slider(
                    value = config.crossfeedPct.toFloat(),
                    valueRange = 0f..100f,
                    onValueChange = { onConfigChange(config.copy(crossfeedPct = it.toInt())) },
                    colors = wellSliderColors(),
                )
            }
        }

        // Loudness Contour & Normalization
        LabCard(
            title = "Loudness Contour",
            subtitle = "Dynamic bass/treble balance at lower volumes",
            checked = config.loudnessContour,
            onToggle = { onConfigChange(config.copy(loudnessContour = it)) },
        )
        LabCard(
            title = "Loudness Normalization",
            subtitle = "Keeps track volume consistent across albums",
            checked = config.loudnessNorm,
            onToggle = { onConfigChange(config.copy(loudnessNorm = it)) },
        )

        // Pitch Shift
        Surface(
            shape = RoundedCornerShape(AudioLabPalette.CardRadius),
            color = AudioLabPalette.Card,
            border = BorderStroke(AudioLabPalette.BorderWidth, AudioLabPalette.CardBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("Pitch Shift", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Text("Real-time semitone transpose", color = AudioLabPalette.PillInactiveFg, fontSize = 12.sp)
                    }
                    Text("%+.1f st".format(config.pitchSemitones), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(AudioLabPalette.WellRadius))
                        .background(AudioLabPalette.Well)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Slider(
                        value = config.pitchSemitones,
                        valueRange = -12f..12f,
                        onValueChange = { onConfigChange(config.copy(pitchSemitones = it)) },
                        colors = wellSliderColors(),
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("-12 st", color = Color(0xFF8E8E93), fontSize = 10.sp)
                        Text("0", color = Color(0xFF8E8E93), fontSize = 10.sp)
                        Text("+12 st", color = Color(0xFF8E8E93), fontSize = 10.sp)
                    }
                }
            }
        }

        // Vocal Separator / Karaoke
        Surface(
            shape = RoundedCornerShape(AudioLabPalette.CardRadius),
            color = AudioLabPalette.Card,
            border = BorderStroke(AudioLabPalette.BorderWidth, AudioLabPalette.CardBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column {
                    Text("Vocal Separator", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text("Isolate vocals or create karaoke backing tracks", color = AudioLabPalette.PillInactiveFg, fontSize = 12.sp)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(50))
                        .background(AudioLabPalette.Well)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    VOCAL_MODES.forEach { (mode, label) ->
                        val active = config.vocalMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(50))
                                .background(if (active) AudioLabPalette.PillActiveBg else Color.Transparent)
                                .clickable {
                                    val updated = when (mode) {
                                        1 -> config.copy(vocalMode = 1, vocalLevelPct = 15, instrumentalLevelPct = 100)
                                        2 -> config.copy(vocalMode = 2, vocalLevelPct = 115, instrumentalLevelPct = 20)
                                        else -> config.copy(vocalMode = mode)
                                    }
                                    onConfigChange(updated)
                                }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                color = if (active) AudioLabPalette.PillActiveFg else AudioLabPalette.PillInactiveFg,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
                if (config.vocalMode != 0) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(AudioLabPalette.WellRadius))
                            .background(AudioLabPalette.Well)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Vocals", color = Color(0xFF8E8E93), fontSize = 12.sp)
                            Text("${config.vocalLevelPct}%", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Slider(
                            value = config.vocalLevelPct.toFloat(),
                            valueRange = 0f..150f,
                            onValueChange = { onConfigChange(config.copy(vocalMode = 3, vocalLevelPct = it.toInt())) },
                            colors = wellSliderColors(),
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Instrumental", color = Color(0xFF8E8E93), fontSize = 12.sp)
                            Text("${config.instrumentalLevelPct}%", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Slider(
                            value = config.instrumentalLevelPct.toFloat(),
                            valueRange = 0f..150f,
                            onValueChange = { onConfigChange(config.copy(vocalMode = 3, instrumentalLevelPct = it.toInt())) },
                            colors = wellSliderColors(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LabCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit,
    content: (@Composable () -> Unit)? = null,
) {
    Surface(
        shape = RoundedCornerShape(AudioLabPalette.CardRadius),
        color = AudioLabPalette.Card,
        border = BorderStroke(AudioLabPalette.BorderWidth, AudioLabPalette.CardBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text(subtitle, color = AudioLabPalette.PillInactiveFg, fontSize = 12.sp)
                }
                WhitePillToggle(checked = checked, onCheckedChange = onToggle)
            }
            if (content != null) {
                Spacer(Modifier.height(12.dp))
                content()
            }
        }
    }
}

@Composable
private fun wellSliderColors() = SliderDefaults.colors(
    thumbColor = Color.White,
    activeTrackColor = Color.White,
    inactiveTrackColor = Color(0xFF33333A),
)

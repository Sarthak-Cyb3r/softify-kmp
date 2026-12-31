package com.softify.feature.audiolab

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.softify.core.model.AudioLabConfig
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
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
 * 3D Sims perspective room preview matching audio_fx.jpg —
 * #0B0B0D inner rounded box, perspective wireframe room + floor grid, glowing colored spheres
 * with vertical drop stems to translucent ellipses on the floor.
 */
@Composable
fun ThreeDSimsCubeCanvas(
    enabled: Boolean,
    widthPct: Int,
    modifier: Modifier = Modifier.fillMaxWidth().height(148.dp),
) {
    val transition = rememberInfiniteTransition(label = "three_d_sims_cube")
    val animYaw by transition.animateFloat(
        initialValue = -0.14f,
        targetValue = 0.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "cube_yaw",
    )
    val animPulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "cube_pulse",
    )

    val yaw = if (enabled) animYaw else -0.08f
    val pulse = if (enabled) animPulse else 0f

    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(LabInnerRoomBg),
    ) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h * 0.54f
        val boxW = min(w * 0.36f, 152.dp.toPx())
        val boxH = min(h * 0.44f, 68.dp.toPx())
        val boxD = boxW * 0.72f

        val cosY = cos(yaw)
        val sinY = sin(yaw)
        val pitch = 0.34f
        val cosP = cos(pitch)
        val sinP = sin(pitch)

        fun project(x: Float, y: Float, z: Float): Offset {
            // Yaw around Y then tilt slightly downward to reveal floor grid
            val rx = x * cosY - z * sinY
            val rz1 = x * sinY + z * cosY
            val ry = y * cosP - rz1 * sinP
            val rz = y * sinP + rz1 * cosP
            val perspective = 1f / (1f + rz / (boxW * 2.55f))
            return Offset(cx + rx * perspective, cy + ry * perspective)
        }

        val hw = boxW / 2f
        val hh = boxH / 2f
        val hd = boxD / 2f

        // 4×4 perspective floor grid (y = +hh)
        val gridColor = if (enabled) Color(0xFF28282C) else Color(0xFF1A1A1D)
        val gridSteps = 4
        for (i in 1 until gridSteps) {
            val t = -1f + 2f * (i.toFloat() / gridSteps)
            drawLine(
                color = gridColor,
                start = project(t * hw, hh, -hd),
                end = project(t * hw, hh, hd),
                strokeWidth = 0.8.dp.toPx(),
            )
            drawLine(
                color = gridColor,
                start = project(-hw, hh, t * hd),
                end = project(hw, hh, t * hd),
                strokeWidth = 0.8.dp.toPx(),
            )
        }

        // Room wireframe vertices
        val flt = project(-hw, -hh, -hd)
        val frt = project(hw, -hh, -hd)
        val frb = project(hw, hh, -hd)
        val flb = project(-hw, hh, -hd)

        val blt = project(-hw, -hh, hd)
        val brt = project(hw, -hh, hd)
        val brb = project(hw, hh, hd)
        val blb = project(-hw, hh, hd)

        val frontEdge = if (enabled) Color(0x88FFFFFF) else Color(0x36FFFFFF)
        val backEdge = if (enabled) Color(0x3AFFFFFF) else Color(0x1EFFFFFF)
        val stemColor = if (enabled) Color(0x36FFFFFF) else Color(0x18FFFFFF)

        // Back face
        listOf(blt to brt, brt to brb, brb to blb, blb to blt).forEach { (a, b) ->
            drawLine(backEdge, a, b, strokeWidth = 0.9.dp.toPx())
        }
        // Depth & front edges
        listOf(
            flt to blt, frt to brt, frb to brb, flb to blb,
            flt to frt, frt to frb, frb to flb, flb to flt,
        ).forEach { (a, b) ->
            drawLine(frontEdge, a, b, strokeWidth = 1.0.dp.toPx())
        }

        val spread = (widthPct.coerceIn(0, 100) / 100f).coerceAtLeast(0.28f)
        val alpha = if (enabled) 1f else 0.38f
        val haloPulse = 1f + pulse * 0.24f
        val drift = if (enabled) sin(pulse * PI.toFloat()) * 3.dp.toPx() else 0f

        data class SpatialOrb(
            val x: Float,
            val y: Float,
            val z: Float,
            val color: Color,
            val radiusDp: Float,
            val floorScale: Float,
        )

        val orbs = listOf(
            // Back-left blue orb
            SpatialOrb(-hw * 0.56f * spread, -hh * 0.08f + drift, hd * 0.25f, Color(0xFF38BDF8), 4.6f, 1.0f),
            // Back-center amber/gold orb
            SpatialOrb(-hw * 0.08f, -hh * 0.28f - drift * 0.6f, hd * 0.34f, Color(0xFFFACC15), 4.8f, 1.0f),
            // Back-right pink orb
            SpatialOrb(hw * 0.42f * spread, -hh * 0.14f + drift * 0.5f, hd * 0.28f, Color(0xFFF472B6), 4.8f, 1.0f),
            // Center-front bright white core
            SpatialOrb(-hw * 0.02f, hh * 0.16f - drift * 0.3f, -hd * 0.08f, Color(0xFFE5F4FF), 5.6f, 1.5f),
            // Center-right teal/green orb
            SpatialOrb(hw * 0.22f * spread, hh * 0.12f + drift * 0.4f, -hd * 0.18f, Color(0xFF2DD4BF), 5.0f, 1.4f),
            // Deep-left soft lavender orb
            SpatialOrb(-hw * 0.26f * spread, hh * 0.06f - drift * 0.4f, -hd * 0.24f, Color(0xFFC084FC), 3.6f, 0.9f),
        )

        // Draw floor ellipses and vertical drop stems first so spheres float cleanly on top
        orbs.forEach { orb ->
            val p = project(orb.x, orb.y, orb.z)
            val floor = project(orb.x, hh, orb.z)
            val rPx = orb.radiusDp.dp.toPx()

            // Vertical drop stem to floor
            drawLine(
                color = stemColor,
                start = p,
                end = floor,
                strokeWidth = 0.8.dp.toPx(),
                cap = StrokeCap.Round,
            )
            // Translucent perspective floor ellipse
            val rx = rPx * 1.35f * orb.floorScale
            val ry = rx * 0.42f
            drawOval(
                color = orb.color.copy(alpha = 0.22f * alpha),
                topLeft = Offset(floor.x - rx, floor.y - ry),
                size = Size(rx * 2f, ry * 2f),
            )
        }

        // Draw glowing colored spheres with subtle specular highlights
        orbs.forEach { orb ->
            val p = project(orb.x, orb.y, orb.z)
            val rPx = orb.radiusDp.dp.toPx()

            drawCircle(
                color = orb.color.copy(alpha = 0.16f * alpha),
                radius = rPx * 2.5f * haloPulse,
                center = p,
            )
            drawCircle(
                color = orb.color.copy(alpha = 0.34f * alpha),
                radius = rPx * 1.55f,
                center = p,
            )
            drawCircle(
                color = orb.color.copy(alpha = alpha),
                radius = rPx,
                center = p,
            )
            // Crisp specular glint
            drawCircle(
                color = Color.White.copy(alpha = 0.72f * alpha),
                radius = rPx * 0.32f,
                center = Offset(p.x - rPx * 0.28f, p.y - rPx * 0.28f),
            )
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
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                                .background(if (active) Color.White else Color(0xFF28282B))
                                .clickable {
                                    onConfigChange(config.copy(crossfeedEnabled = true, crossfeedPct = pct))
                                }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                color = if (active) Color.Black else Color(0xFFD1D1D6),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
                CapsuleSliderRow(
                    label = "Blend",
                    valueText = "${config.crossfeedPct}%",
                    value = config.crossfeedPct.toFloat(),
                    valueRange = 0f..100f,
                    enabled = config.crossfeedEnabled,
                    onValueChange = { onConfigChange(config.copy(crossfeedPct = it.toInt())) },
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
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(LabCardRadius))
                .background(LabCardBg)
                .padding(18.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("Pitch Shift", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("Real-time semitone transpose", color = LabMutedText, fontSize = 12.sp)
                    }
                    Text(
                        text = formatSignedSemitones(config.pitchSemitones),
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                CapsuleSlider(
                    value = config.pitchSemitones,
                    valueRange = -12f..12f,
                    onValueChange = { onConfigChange(config.copy(pitchSemitones = it)) },
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("-12 st", color = LabMutedText, fontSize = 10.sp)
                    Text("0", color = LabMutedText, fontSize = 10.sp)
                    Text("+12 st", color = LabMutedText, fontSize = 10.sp)
                }
            }
        }

        // Vocal Separator / Karaoke
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(LabCardRadius))
                .background(LabCardBg)
                .padding(18.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column {
                    Text("Vocal Separator", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("Isolate vocals or create karaoke backing tracks", color = LabMutedText, fontSize = 12.sp)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(50))
                        .background(LabWellBg)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    VOCAL_MODES.forEach { (mode, label) ->
                        val active = config.vocalMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(50))
                                .background(if (active) Color.White else Color.Transparent)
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
                                color = if (active) Color.Black else LabSecondaryText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
                if (config.vocalMode != 0) {
                    Spacer(Modifier.height(2.dp))
                    CapsuleSliderRow(
                        label = "Vocals",
                        valueText = "${config.vocalLevelPct}%",
                        value = config.vocalLevelPct.toFloat(),
                        valueRange = 0f..150f,
                        onValueChange = { onConfigChange(config.copy(vocalMode = 3, vocalLevelPct = it.toInt())) },
                    )
                    CapsuleSliderRow(
                        label = "Instrumental",
                        valueText = "${config.instrumentalLevelPct}%",
                        value = config.instrumentalLevelPct.toFloat(),
                        valueRange = 0f..150f,
                        onValueChange = { onConfigChange(config.copy(vocalMode = 3, instrumentalLevelPct = it.toInt())) },
                    )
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
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LabCardRadius))
            .background(LabCardBg)
            .padding(18.dp),
    ) {
        Column {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(subtitle, color = LabMutedText, fontSize = 12.sp)
                }
                WhitePillToggle(checked = checked, onCheckedChange = onToggle)
            }
            if (content != null) {
                Spacer(Modifier.height(14.dp))
                content()
            }
        }
    }
}

private fun formatSignedSemitones(value: Float): String {
    val tenths = (value * 10f).roundToInt()
    val sign = if (tenths >= 0) "+" else "-"
    val absT = abs(tenths)
    return "$sign${absT / 10}.${absT % 10} st"
}

package com.softify.feature.audiolab

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import com.softify.core.design.LocalReduceMotion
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
 * 3D Sims perspective room chamber — #0E0E12 obsidian well, crisp perspective wireframe room
 * + subtle 4×4 floor grid, glowing spatial orbs with drop stems and floor ellipses.
 */
@Composable
fun ThreeDSimsCubeCanvas(
    enabled: Boolean,
    widthPct: Int,
    modifier: Modifier = Modifier.fillMaxWidth().height(148.dp),
) {
    val reduceMotion = LocalReduceMotion.current
    val yaw: Float
    val pulse: Float
    if (enabled && !reduceMotion) {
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
        yaw = animYaw
        pulse = animPulse
    } else if (reduceMotion) {
        yaw = 0f
        pulse = 0.5f
    } else {
        yaw = -0.08f
        pulse = 0f
    }

    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(LabInnerRoomBg),
    ) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h * 0.54f
        val boxW = min(w * 0.42f, 156.dp.toPx())
        val boxH = min(h * 0.46f, 68.dp.toPx())
        val boxD = boxW * 0.72f

        val cosY = cos(yaw)
        val sinY = sin(yaw)
        val pitch = 0.34f
        val cosP = cos(pitch)
        val sinP = sin(pitch)

        fun project(x: Float, y: Float, z: Float): Offset {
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

        val gridColor = if (enabled) Color(0xFF1F1F26) else Color(0xFF14141A)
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

        val flt = project(-hw, -hh, -hd)
        val frt = project(hw, -hh, -hd)
        val frb = project(hw, hh, -hd)
        val flb = project(-hw, hh, -hd)

        val blt = project(-hw, -hh, hd)
        val brt = project(hw, -hh, hd)
        val brb = project(hw, hh, hd)
        val blb = project(-hw, hh, hd)

        val frontEdge = if (enabled) Color(0x78F5F5F7) else Color(0x2EF5F5F7)
        val backEdge = if (enabled) Color(0x32F5F5F7) else Color(0x18F5F5F7)
        val stemColor = if (enabled) Color(0x32F5F5F7) else Color(0x16F5F5F7)

        listOf(blt to brt, brt to brb, brb to blb, blb to blt).forEach { (a, b) ->
            drawLine(backEdge, a, b, strokeWidth = 0.9.dp.toPx())
        }
        listOf(
            flt to blt, frt to brt, frb to brb, flb to blb,
            flt to frt, frt to frb, frb to flb, flb to flt,
        ).forEach { (a, b) ->
            drawLine(frontEdge, a, b, strokeWidth = 1.0.dp.toPx())
        }

        val spread = (widthPct.coerceIn(0, 100) / 100f).coerceAtLeast(0.28f)
        val alpha = if (enabled) 1f else 0.36f
        val haloPulse = 1f + pulse * 0.22f
        val drift = if (enabled && !reduceMotion) sin(pulse * PI.toFloat()) * 3.dp.toPx() else 0f

        data class SpatialOrb(
            val x: Float,
            val y: Float,
            val z: Float,
            val color: Color,
            val radiusDp: Float,
            val floorScale: Float,
        )

        val orbs = listOf(
            SpatialOrb(-hw * 0.56f * spread, -hh * 0.08f + drift, hd * 0.25f, Color(0xFF38BDF8), 4.6f, 1.0f),
            SpatialOrb(-hw * 0.08f, -hh * 0.28f - drift * 0.6f, hd * 0.34f, Color(0xFFFACC15), 4.8f, 1.0f),
            SpatialOrb(hw * 0.42f * spread, -hh * 0.14f + drift * 0.5f, hd * 0.28f, Color(0xFFF472B6), 4.8f, 1.0f),
            SpatialOrb(-hw * 0.02f, hh * 0.16f - drift * 0.3f, -hd * 0.08f, Color(0xFFE5F4FF), 5.6f, 1.5f),
            SpatialOrb(hw * 0.22f * spread, hh * 0.12f + drift * 0.4f, -hd * 0.18f, Color(0xFF2DD4BF), 5.0f, 1.4f),
            SpatialOrb(-hw * 0.26f * spread, hh * 0.06f - drift * 0.4f, -hd * 0.24f, Color(0xFFC084FC), 3.6f, 0.9f),
        )

        orbs.forEach { orb ->
            val p = project(orb.x, orb.y, orb.z)
            val floor = project(orb.x, hh, orb.z)
            val rPx = orb.radiusDp.dp.toPx()

            drawLine(
                color = stemColor,
                start = p,
                end = floor,
                strokeWidth = 0.8.dp.toPx(),
                cap = StrokeCap.Round,
            )
            val rx = rPx * 1.35f * orb.floorScale
            val ry = rx * 0.42f
            drawOval(
                color = orb.color.copy(alpha = 0.22f * alpha),
                topLeft = Offset(floor.x - rx, floor.y - ry),
                size = Size(rx * 2f, ry * 2f),
            )
        }

        orbs.forEach { orb ->
            val p = project(orb.x, orb.y, orb.z)
            val rPx = orb.radiusDp.dp.toPx()

            drawCircle(
                color = orb.color.copy(alpha = 0.15f * alpha),
                radius = rPx * 2.4f * haloPulse,
                center = p,
            )
            drawCircle(
                color = orb.color.copy(alpha = 0.32f * alpha),
                radius = rPx * 1.5f,
                center = p,
            )
            drawCircle(
                color = orb.color.copy(alpha = alpha),
                radius = rPx,
                center = p,
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.72f * alpha),
                radius = rPx * 0.3f,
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
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val isWide = maxWidth >= 680.dp

        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    LabCard(
                        title = "Dolby Atmos Surround",
                        subtitle = "Deep bass warmth & crisp airy stage",
                        checked = config.dolbyAtmosEnabled,
                        onToggle = { enabled ->
                            onConfigChange(config.copy(dolbyAtmosEnabled = enabled))
                        },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    ) {
                        DolbyContourMetrics(enabled = config.dolbyAtmosEnabled)
                    }
                    CrossfeedCard(
                        config = config,
                        onConfigChange = onConfigChange,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    LabCard(
                        title = "Loudness Contour",
                        subtitle = "Dynamic bass/treble balance at lower volumes",
                        checked = config.loudnessContour,
                        onToggle = { onConfigChange(config.copy(loudnessContour = it)) },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                    LabCard(
                        title = "Loudness Normalization",
                        subtitle = "Keeps track volume consistent across albums",
                        checked = config.loudnessNorm,
                        onToggle = { onConfigChange(config.copy(loudnessNorm = it)) },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    PitchShiftCard(
                        config = config,
                        onConfigChange = onConfigChange,
                        modifier = Modifier.weight(1f),
                    )
                    VocalSeparatorCard(
                        config = config,
                        onConfigChange = onConfigChange,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                LabCard(
                    title = "Dolby Atmos Surround",
                    subtitle = "Deep bass warmth & crisp airy stage",
                    checked = config.dolbyAtmosEnabled,
                    onToggle = { enabled ->
                        onConfigChange(config.copy(dolbyAtmosEnabled = enabled))
                    },
                ) {
                    DolbyContourMetrics(enabled = config.dolbyAtmosEnabled)
                }
                CrossfeedCard(config = config, onConfigChange = onConfigChange)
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
                PitchShiftCard(config = config, onConfigChange = onConfigChange)
                VocalSeparatorCard(config = config, onConfigChange = onConfigChange)
            }
        }
    }
}

@Composable
private fun CrossfeedCard(
    config: AudioLabConfig,
    onConfigChange: (AudioLabConfig) -> Unit,
    modifier: Modifier = Modifier,
) {
    LabCard(
        title = "BS2B Crossfeed",
        subtitle = "Natural speaker-like imaging for headphones",
        checked = config.crossfeedEnabled,
        onToggle = { onConfigChange(config.copy(crossfeedEnabled = it)) },
        modifier = modifier,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CROSSFEED_PRESETS.forEach { (label, pct) ->
                    val active = config.crossfeedPct == pct
                    val interactionSource = remember { MutableInteractionSource() }
                    val isHovered by interactionSource.collectIsHoveredAsState()
                    val bg by animateColorAsState(
                        targetValue = when {
                            active -> LabTextPrimary
                            isHovered -> Color(0xFF2B2B35)
                            else -> LabPillBg
                        },
                        animationSpec = tween(140),
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(50))
                            .background(bg)
                            .hoverable(interactionSource)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                onClick = {
                                    onConfigChange(config.copy(crossfeedEnabled = true, crossfeedPct = pct))
                                },
                            )
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            color = if (active) LabSheetBg else LabTextPrimary,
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
}

@Composable
private fun PitchShiftCard(
    config: AudioLabConfig,
    onConfigChange: (AudioLabConfig) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LabCardRadius))
            .background(LabCardBg)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Pitch Shift", color = LabTextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text("Real-time semitone transpose", color = LabMutedText, fontSize = 12.sp)
            }
            Text(
                text = formatSignedSemitones(config.pitchSemitones),
                color = if (abs(config.pitchSemitones) > 0.05f) LabStatusGreen else LabTextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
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

@Composable
private fun VocalSeparatorCard(
    config: AudioLabConfig,
    onConfigChange: (AudioLabConfig) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LabCardRadius))
            .background(LabCardBg)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Vocal Separator", color = LabTextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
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
                        .background(if (active) LabTextPrimary else Color.Transparent)
                        .clickable {
                            val updated = when (mode) {
                                0 -> config.copy(vocalMode = 0, vocalLevelPct = 100, instrumentalLevelPct = 100)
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
                        color = if (active) LabSheetBg else LabSecondaryText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
        if (config.vocalMode == 1 || config.vocalMode == 2) {
            Text(
                text = if (config.vocalMode == 1) {
                    "Karaoke active — vocals are heavily attenuated."
                } else {
                    "Acapella active — instruments are heavily muted."
                },
                color = Color(0xFFFBBF24),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
            )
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

@Composable
private fun LabCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    content: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LabCardRadius))
            .background(LabCardBg)
            .padding(20.dp),
        verticalArrangement = if (content != null) Arrangement.SpaceBetween else Arrangement.Center,
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                Modifier.weight(1f).padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(title, color = LabTextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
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

@Composable
private fun DolbyContourMetrics(enabled: Boolean) {
    val metrics = listOf(
        "SUB BASS" to "+2.5 dB",
        "AIR SHELF" to "+2.8 dB",
        "STAGE FLOOR" to "≥ 72%",
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            metrics.forEach { (label, value) ->
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(LabWellBg)
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = label,
                        color = LabMutedText,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                    )
                    Text(
                        text = value,
                        color = if (enabled) LabTextPrimary else LabSecondaryText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        Text(
            text = if (enabled) {
                "Active psychoacoustic contour applied without overriding 8D or Reverb."
            } else {
                "Enable to lift low-end warmth, air sparkle, and minimum stereo width."
            },
            color = LabMutedText,
            fontSize = 11.sp,
            lineHeight = 15.sp,
        )
    }
}

private fun formatSignedSemitones(value: Float): String {
    val tenths = (value * 10f).roundToInt()
    val sign = if (tenths >= 0) "+" else "-"
    val absT = abs(tenths)
    return "$sign${absT / 10}.${absT % 10} st"
}

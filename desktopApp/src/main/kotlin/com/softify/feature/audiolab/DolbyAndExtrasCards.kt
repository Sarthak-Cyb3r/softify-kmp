package com.softify.feature.audiolab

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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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

/**
 * 3D Sims cube visualizer, Dolby Atmos Surround, BS2B Crossfeed, Loudness, Pitch Shift & Vocal Separator cards.
 */
@Composable
fun ThreeDSimsCubeCanvas(
    enabled: Boolean,
    widthPct: Int,
    modifier: Modifier = Modifier.fillMaxWidth().height(110.dp),
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val padX = w * 0.24f
        val padY = h * 0.14f
        val depthX = w * 0.08f
        val depthY = h * 0.14f
        val stroke = if (enabled) Color(0x66FFFFFF) else Color(0x28FFFFFF)

        // Front rectangle
        val flt = Offset(padX, padY)
        val frt = Offset(w - padX, padY)
        val frb = Offset(w - padX, h - padY)
        val flb = Offset(padX, h - padY)
        // Back rectangle
        val blt = Offset(padX + depthX, padY - depthY * 0.4f)
        val brt = Offset(w - padX - depthX * 0.2f, padY - depthY * 0.4f)
        val brb = Offset(w - padX - depthX * 0.2f, h - padY - depthY * 0.6f)
        val blb = Offset(padX + depthX, h - padY - depthY * 0.6f)

        listOf(
            flt to frt, frt to frb, frb to flb, flb to flt,
            blt to brt, brt to brb, brb to blb, blb to blt,
            flt to blt, frt to brt, frb to brb, flb to blb,
        ).forEach { (a, b) -> drawLine(stroke, a, b, strokeWidth = 1.6f) }

        val spread = (widthPct.coerceIn(0, 100) / 100f)
        val cx = w / 2f
        val cy = h / 2f
        val nodes = listOf(
            Triple(Offset(cx - w * 0.12f * spread, cy - h * 0.18f), Color(0xFF38BDF8), 7f),
            Triple(Offset(cx + w * 0.11f * spread, cy - h * 0.14f), Color(0xFF4ADE80), 7f),
            Triple(Offset(cx - w * 0.03f, cy + h * 0.22f), Color(0xFFFACC15), 7f),
            Triple(Offset(cx + w * 0.02f, cy - h * 0.30f), Color(0xFFC084FC), 6f),
            Triple(Offset(cx, cy), Color.White, 8f),
        )
        nodes.forEach { (pos, col, r) ->
            val alpha = if (enabled) 1f else 0.4f
            drawCircle(col.copy(alpha = 0.28f * alpha), radius = r * 1.9f, center = pos)
            drawCircle(col.copy(alpha = alpha), radius = r, center = pos)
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
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Blend", color = Color.White, fontSize = 12.sp)
                Text("${config.crossfeedPct}%", color = AudioLabPalette.PillInactiveFg, fontSize = 12.sp)
            }
            Slider(
                value = config.crossfeedPct.toFloat(),
                valueRange = 0f..100f,
                onValueChange = { onConfigChange(config.copy(crossfeedPct = it.toInt())) },
                colors = labSliderColors(),
            )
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
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("Pitch Shift", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Text("Real-time semitone transpose", color = AudioLabPalette.PillInactiveFg, fontSize = 12.sp)
                    }
                    Text("%+.1f st".format(config.pitchSemitones), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                Slider(
                    value = config.pitchSemitones,
                    valueRange = -12f..12f,
                    onValueChange = { onConfigChange(config.copy(pitchSemitones = it)) },
                    colors = labSliderColors(),
                )
            }
        }

        // Vocal Separator / Karaoke
        Surface(
            shape = RoundedCornerShape(AudioLabPalette.CardRadius),
            color = AudioLabPalette.Card,
            border = BorderStroke(AudioLabPalette.BorderWidth, AudioLabPalette.CardBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Vocal Separator", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "Off", 1 to "Karaoke", 2 to "Vocals", 3 to "Custom").forEach { (mode, label) ->
                        val active = config.vocalMode == mode
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (active) AudioLabPalette.PillActiveBg else AudioLabPalette.PillInactiveBg)
                                .clickable { onConfigChange(config.copy(vocalMode = mode)) }
                                .padding(horizontal = 14.dp, vertical = 7.dp),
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
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Vocals", color = Color.White, fontSize = 12.sp)
                        Text("${config.vocalLevelPct}%", color = AudioLabPalette.PillInactiveFg, fontSize = 12.sp)
                    }
                    Slider(
                        value = config.vocalLevelPct.toFloat(),
                        valueRange = 0f..150f,
                        onValueChange = { onConfigChange(config.copy(vocalLevelPct = it.toInt())) },
                        colors = labSliderColors(),
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Instrumental", color = Color.White, fontSize = 12.sp)
                        Text("${config.instrumentalLevelPct}%", color = AudioLabPalette.PillInactiveFg, fontSize = 12.sp)
                    }
                    Slider(
                        value = config.instrumentalLevelPct.toFloat(),
                        valueRange = 0f..150f,
                        onValueChange = { onConfigChange(config.copy(instrumentalLevelPct = it.toInt())) },
                        colors = labSliderColors(),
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
    Surface(
        shape = RoundedCornerShape(AudioLabPalette.CardRadius),
        color = AudioLabPalette.Card,
        border = BorderStroke(AudioLabPalette.BorderWidth, AudioLabPalette.CardBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text(subtitle, color = AudioLabPalette.PillInactiveFg, fontSize = 12.sp)
                }
                Switch(
                    checked = checked,
                    onCheckedChange = onToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.Black,
                        checkedTrackColor = Color.White,
                        uncheckedThumbColor = Color.White,
                        uncheckedTrackColor = AudioLabPalette.Well,
                    ),
                )
            }
            if (content != null) {
                Spacer(Modifier.height(10.dp))
                content()
            }
        }
    }
}

@Composable
private fun labSliderColors() = SliderDefaults.colors(
    thumbColor = Color.White,
    activeTrackColor = Color.White,
    inactiveTrackColor = AudioLabPalette.Well,
)

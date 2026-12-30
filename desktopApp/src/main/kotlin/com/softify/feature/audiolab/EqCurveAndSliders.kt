package com.softify.feature.audiolab

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.softify.core.design.AudioLabPalette
import com.softify.data.autoeq.AutoEqEntry
import com.softify.data.autoeq.AutoEqService
import kotlinx.coroutines.launch

private val EQ_LABELS = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")

val EQ_PRESETS: List<Pair<String, List<Float>>> = listOf(
    "Flat" to List(10) { 0f },
    "Bass Boost" to listOf(6f, 5f, 4f, 2f, 0f, 0f, 0f, 1f, 2f, 2f),
    "Vocal" to listOf(-2f, -1f, 0f, 2f, 4f, 4f, 3f, 1f, 0f, -1f),
    "V-Shape" to listOf(5f, 4f, 1f, -2f, -3f, -2f, 1f, 3f, 4f, 5f),
    "Late Night" to listOf(3f, 2f, 1f, 0f, -1f, -1f, 0f, 1f, 2f, 1f),
    "Acoustic" to listOf(2f, 2f, 1f, 0f, 1f, 2f, 3f, 2f, 2f, 1f),
)

@Composable
fun EqCurveAndSliders(
    enabled: Boolean,
    bandsDb: List<Float>,
    onBandsChange: (List<Float>) -> Unit,
    onAuditionOriginalChange: (Boolean) -> Unit,
    autoEqService: AutoEqService? = null,
) {
    val scope = rememberCoroutineScope()
    var activePreset by remember { mutableStateOf("Flat") }
    var holdingAb by remember { mutableStateOf(false) }
    var autoEqQuery by remember { mutableStateOf("") }
    var autoEqResults by remember { mutableStateOf<List<AutoEqEntry>>(emptyList()) }
    var autoEqStatus by remember { mutableStateOf<String?>(null) }

    val safeBands = List(10) { idx -> bandsDb.getOrElse(idx) { 0f }.coerceIn(-12f, 12f) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Frequency response curve
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp)
                .clip(RoundedCornerShape(AudioLabPalette.WellRadius))
                .background(AudioLabPalette.Well)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Canvas(modifier = Modifier.fillMaxWidth().height(84.dp)) {
                val midY = size.height / 2f
                drawLine(
                    color = Color(0x1FFFFFFF),
                    start = Offset(0f, midY),
                    end = Offset(size.width, midY),
                    strokeWidth = 1f,
                )
                val stepX = size.width / (safeBands.size - 1).coerceAtLeast(1)
                val pts = safeBands.mapIndexed { i, db ->
                    val x = i * stepX
                    val y = midY - (db / 12f) * (size.height * 0.44f)
                    Offset(x, y)
                }
                val curve = Path().apply {
                    moveTo(pts.first().x, pts.first().y)
                    for (i in 0 until pts.lastIndex) {
                        val p0 = pts[i]
                        val p1 = pts[i + 1]
                        val cx = (p0.x + p1.x) / 2f
                        cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                    }
                }
                val fillPath = Path().apply {
                    addPath(curve)
                    lineTo(size.width, size.height)
                    lineTo(0f, size.height)
                    close()
                }
                val lineColor = if (enabled && !holdingAb) Color.White else Color(0x55FFFFFF)
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            if (enabled && !holdingAb) Color(0x2EFFFFFF) else Color(0x0DFFFFFF),
                            Color.Transparent,
                        ),
                    ),
                )
                drawPath(
                    path = curve,
                    color = lineColor,
                    style = Stroke(width = 2.5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                pts.forEach { p ->
                    drawCircle(color = lineColor, radius = 4f, center = p)
                }
            }
        }

        // Preset pills
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            EQ_PRESETS.forEach { (name, values) ->
                val isActive = activePreset == name
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (isActive) AudioLabPalette.PillActiveBg else AudioLabPalette.PillInactiveBg)
                        .clickable {
                            activePreset = name
                            onBandsChange(values)
                        }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = name,
                        color = if (isActive) AudioLabPalette.PillActiveFg else AudioLabPalette.PillInactiveFg,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        // Vertical 10-band sliders
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            EQ_LABELS.forEachIndexed { idx, label ->
                val v = safeBands[idx]
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("%+.0f".format(v), color = AudioLabPalette.PillInactiveFg, fontSize = 10.sp)
                    VerticalEqSlider(
                        value = v,
                        enabled = enabled && !holdingAb,
                        onValueChange = { nv ->
                            activePreset = "Custom"
                            val updated = safeBands.toMutableList()
                            updated[idx] = nv
                            onBandsChange(updated)
                        },
                        modifier = Modifier.height(128.dp),
                    )
                    Text(label, color = AudioLabPalette.PillInactiveFg, fontSize = 10.sp)
                }
            }
        }

        // Hold to A/B Audition Original Sound
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(50))
                .background(if (holdingAb) Color.White else AudioLabPalette.Well)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            holdingAb = true
                            onAuditionOriginalChange(true)
                            try {
                                awaitRelease()
                            } finally {
                                holdingAb = false
                                onAuditionOriginalChange(false)
                            }
                        },
                    )
                }
                .padding(vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (holdingAb) "Auditioning Original (Dry)" else "Hold to A/B Audition Original Sound",
                color = if (holdingAb) Color.Black else Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }

        // AutoEq Headphone Picker
        if (autoEqService != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(AudioLabPalette.WellRadius))
                    .background(AudioLabPalette.Well)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("AutoEq Headphone Database", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = autoEqQuery,
                        onValueChange = { autoEqQuery = it },
                        placeholder = { Text("Sony WH-1000XM4, Rockerz 421...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White)
                            .clickable {
                                scope.launch {
                                    autoEqStatus = "Searching..."
                                    autoEqResults = autoEqService.search(autoEqQuery, limit = 8)
                                    autoEqStatus = if (autoEqResults.isEmpty()) "No matching profiles" else null
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        Text("Find", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                autoEqStatus?.let {
                    Text(it, color = AudioLabPalette.PillInactiveFg, fontSize = 11.sp)
                }
                autoEqResults.forEach { entry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(AudioLabPalette.Card)
                            .clickable {
                                scope.launch {
                                    autoEqStatus = "Applying ${entry.name}..."
                                    val profile = autoEqService.fetchProfile(entry)
                                    if (profile != null) {
                                        activePreset = entry.name
                                        onBandsChange(profile)
                                        autoEqStatus = "Applied: ${entry.name}"
                                    } else {
                                        autoEqStatus = "Failed to load ${entry.name}"
                                    }
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(entry.name, color = Color.White, fontSize = 12.sp)
                        Text("Apply", color = AudioLabPalette.PillInactiveFg, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun VerticalEqSlider(
    value: Float,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    Slider(
        value = value,
        enabled = enabled,
        valueRange = -12f..12f,
        onValueChange = onValueChange,
        colors = SliderDefaults.colors(
            thumbColor = Color.White,
            activeTrackColor = Color.White,
            inactiveTrackColor = Color(0xFF2B2B30),
        ),
        modifier = modifier
            .graphicsLayer {
                rotationZ = 270f
                transformOrigin = TransformOrigin(0.5f, 0.5f)
            }
            .layout { measurable, constraints ->
                val placeable = measurable.measure(
                    Constraints(
                        minWidth = constraints.minHeight,
                        maxWidth = constraints.maxHeight,
                        minHeight = constraints.minWidth,
                        maxHeight = constraints.maxHeight,
                    ),
                )
                layout(placeable.height, placeable.width) {
                    placeable.place(
                        x = -(placeable.width - placeable.height) / 2,
                        y = (placeable.width - placeable.height) / 2,
                    )
                }
            },
    )
}

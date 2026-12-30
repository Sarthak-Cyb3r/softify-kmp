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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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

// 10 EQ node colors (31 Hz → 16 kHz) from DESIGN.md §1.2
private val EQ_NODE_COLORS = listOf(
    Color(0xFFF472B6),
    Color(0xFFFB923C),
    Color(0xFFFACC15),
    Color(0xFF4ADE80),
    Color(0xFF2DD4BF),
    Color(0xFF38BDF8),
    Color(0xFF818CF8),
    Color(0xFFC084FC),
    Color(0xFFE879F9),
    Color(0xFFFB7185),
)

private data class OfflineEqProfile(
    val name: String,
    val source: String,
    val bandsDb: List<Float>,
)

private val OFFLINE_HEADPHONE_PROFILES = listOf(
    OfflineEqProfile("Sennheiser HD 600", "oratory1990 · Harman Over-Ear", listOf(5.0f, 4.0f, 1.5f, 0f, -1f, 0f, 0.5f, -1.5f, 1.0f, 0.5f)),
    OfflineEqProfile("Sony WH-1000XM5", "oratory1990 · Harman Over-Ear", listOf(-2.5f, -3.5f, -3.5f, -2f, 1f, 2f, 2.5f, 1.5f, 0.5f, 1.0f)),
    OfflineEqProfile("AirPods Pro 2", "crinacle · 711", listOf(1.5f, 1.0f, -1.0f, -1f, 0f, 0.5f, 1.5f, 1.5f, 0f, 0.5f)),
    OfflineEqProfile("Audio-Technica ATH-M50x", "oratory1990 · Harman Over-Ear", listOf(1.0f, -1.5f, -2.5f, -1f, 1.5f, 1.0f, 0.5f, -1.5f, -1.5f, 0f)),
    OfflineEqProfile("1Custom SA02", "crinacle · 711", listOf(2.0f, 1.5f, 0.0f, -0.5f, 0.5f, 1.0f, 0.5f, -1.0f, -0.5f, 0.5f)),
    OfflineEqProfile("1MORE Aero (ANC On)", "HypetheSonics · GRAS RA0045", listOf(-1.5f, -2.0f, -1.0f, 0.5f, 1.0f, 1.5f, 1.0f, 0.0f, -1.0f, 0.5f)),
)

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
    val eqActive = enabled && !holdingAb
    var selectedBand by remember { mutableStateOf(-1) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Frequency response curve with +12 / 0 / -12 dB grid & DESIGN.md §1.2 node colors
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(116.dp)
                .clip(RoundedCornerShape(AudioLabPalette.WellRadius))
                .background(AudioLabPalette.Well)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.width(24.dp).fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End,
                ) {
                    Text("+12", color = Color(0xFF8E8E93), fontSize = 9.sp)
                    Text("0", color = Color(0xFF8E8E93), fontSize = 9.sp)
                    Text("-12", color = Color(0xFF8E8E93), fontSize = 9.sp)
                }
                Spacer(Modifier.width(8.dp))
                Canvas(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    val topY = size.height * 0.06f
                    val botY = size.height * 0.94f
                    val midY = (topY + botY) / 2f
                    val halfSpan = (botY - topY) / 2f

                    // Subtle intermediate grid lines (+6 / -6 dB)
                    drawLine(Color(0x0AFFFFFF), Offset(0f, topY + halfSpan * 0.5f), Offset(size.width, topY + halfSpan * 0.5f), 1f)
                    drawLine(Color(0x0AFFFFFF), Offset(0f, midY + halfSpan * 0.5f), Offset(size.width, midY + halfSpan * 0.5f), 1f)
                    // Primary horizontal grid lines (+12 / 0 / -12 dB)
                    drawLine(Color(0x14FFFFFF), Offset(0f, topY), Offset(size.width, topY), 1f)
                    drawLine(Color(0x28FFFFFF), Offset(0f, midY), Offset(size.width, midY), 1f)
                    drawLine(Color(0x14FFFFFF), Offset(0f, botY), Offset(size.width, botY), 1f)

                    val padX = 6f
                    val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
                    val stepX = usableW / (safeBands.size - 1).coerceAtLeast(1)
                    val pts = safeBands.mapIndexed { i, db ->
                        val x = padX + i * stepX
                        val y = midY - (db / 12f) * halfSpan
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
                        lineTo(pts.last().x, botY)
                        lineTo(pts.first().x, botY)
                        close()
                    }
                    val curveColors = EQ_NODE_COLORS.map { it.copy(alpha = if (eqActive) 1f else 0.32f) }
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                if (eqActive) Color(0x22FFFFFF) else Color(0x0AFFFFFF),
                                Color.Transparent,
                            ),
                            startY = topY,
                            endY = botY,
                        ),
                    )
                    drawPath(
                        path = curve,
                        brush = Brush.horizontalGradient(colors = curveColors, startX = padX, endX = size.width - padX),
                        style = Stroke(width = 2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                    pts.forEachIndexed { i, p ->
                        val nodeColor = EQ_NODE_COLORS[i]
                        val isSelected = i == selectedBand
                        val nodeAlpha = if (eqActive) 1f else 0.38f
                        if (eqActive) {
                            drawCircle(
                                color = nodeColor.copy(alpha = if (isSelected) 0.32f else 0.20f),
                                radius = if (isSelected) 12f else 8.5f,
                                center = p,
                            )
                        }
                        drawCircle(
                            color = nodeColor.copy(alpha = nodeAlpha),
                            radius = if (isSelected) 6f else 4.5f,
                            center = p,
                        )
                    }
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
                val bandColor = EQ_NODE_COLORS[idx]
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("%+.0f".format(v), color = AudioLabPalette.PillInactiveFg, fontSize = 10.sp)
                    VerticalEqSlider(
                        value = v,
                        enabled = eqActive,
                        accentColor = bandColor,
                        onValueChange = { nv ->
                            activePreset = "Custom"
                            selectedBand = idx
                            val updated = safeBands.toMutableList()
                            updated[idx] = nv
                            onBandsChange(updated)
                        },
                        modifier = Modifier.height(128.dp),
                    )
                    Spacer(Modifier.height(2.dp))
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(bandColor.copy(alpha = if (eqActive) 0.95f else 0.35f)),
                    )
                    Spacer(Modifier.height(2.dp))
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
                                    val live = runCatching { autoEqService.search(autoEqQuery, limit = 8) }
                                        .getOrDefault(emptyList())
                                    autoEqResults = live
                                    autoEqStatus = if (live.isEmpty()) {
                                        "Live search unavailable — showing curated offline profiles"
                                    } else {
                                        null
                                    }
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
                if (autoEqResults.isNotEmpty()) {
                    autoEqResults.forEach { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(AudioLabPalette.Card)
                                .clickable {
                                    scope.launch {
                                        autoEqStatus = "Applying ${entry.name}..."
                                        val profile = runCatching { autoEqService.fetchProfile(entry) }.getOrNull()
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
                } else {
                    val q = autoEqQuery.trim().lowercase()
                    val filteredOffline = OFFLINE_HEADPHONE_PROFILES.filter {
                        q.isEmpty() || it.name.lowercase().contains(q) || it.source.lowercase().contains(q)
                    }.ifEmpty { OFFLINE_HEADPHONE_PROFILES }
                    filteredOffline.forEach { profile ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(AudioLabPalette.Card)
                                .clickable {
                                    activePreset = profile.name
                                    onBandsChange(profile.bandsDb)
                                    autoEqStatus = "Applied offline profile: ${profile.name}"
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(profile.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                Text(profile.source, color = Color(0xFF8E8E93), fontSize = 10.sp)
                            }
                            Text(
                                text = if (activePreset == profile.name) "Active" else "Offline",
                                color = if (activePreset == profile.name) Color(0xFF4ADE80) else AudioLabPalette.PillInactiveFg,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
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
    accentColor: Color,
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
            activeTrackColor = accentColor.copy(alpha = 0.85f),
            inactiveTrackColor = Color(0xFF2B2B30),
            disabledThumbColor = Color(0x66FFFFFF),
            disabledActiveTrackColor = accentColor.copy(alpha = 0.28f),
            disabledInactiveTrackColor = Color(0xFF222226),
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

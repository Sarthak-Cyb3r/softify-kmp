package com.softify.feature.audiolab

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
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
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.softify.data.autoeq.AutoEqEntry
import com.softify.data.autoeq.AutoEqService
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private val EQ_LABELS = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")
private val EQ_NODE_LABELS = listOf("31Hz", "62Hz", "125Hz", "250Hz", "500Hz", "1kHz", "2kHz", "4kHz", "8kHz", "16kHz")
private val EQ_AXIS_LABELS = listOf("20", "50", "100", "200", "500", "1k", "2k", "5k", "10k", "20k")

// 10 EQ node colors matching eq_graph.jpg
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

private val EqGridLineColor = Color(0xFF222224)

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
    var activePreset by remember { mutableStateOf("Custom") }
    var holdingAb by remember { mutableStateOf(false) }
    var autoEqQuery by remember { mutableStateOf("") }
    var autoEqResults by remember { mutableStateOf<List<AutoEqEntry>>(emptyList()) }
    var autoEqStatus by remember { mutableStateOf<String?>(null) }

    val safeBands = List(10) { idx -> bandsDb.getOrElse(idx) { 0f }.coerceIn(-12f, 12f) }
    val currentSafeBands by rememberUpdatedState(safeBands)
    val currentOnBandsChange by rememberUpdatedState(onBandsChange)
    val eqActive = enabled && !holdingAb
    var selectedBand by remember { mutableStateOf(0) }
    val currentSelectedBand by rememberUpdatedState(selectedBand)
    val activeNodeColor = EQ_NODE_COLORS[selectedBand.coerceIn(0, 9)]

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Preset pills matching eq_graph.jpg
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PillButton(
                label = "Custom",
                active = activePreset == "Custom",
                onClick = { activePreset = "Custom" },
            )
            EQ_PRESETS.forEach { (name, values) ->
                PillButton(
                    label = name,
                    active = activePreset == name,
                    onClick = {
                        activePreset = name
                        onBandsChange(values)
                    },
                )
            }
        }

        SectionEyebrow("GRAPH EDITOR")

        // Main Frequency Response graph card matching eq_graph.jpg
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(LabCardRadius))
                .background(LabCardBg)
                .padding(18.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "FREQUENCY RESPONSE",
                        color = LabSecondaryText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp,
                    )
                    Text(
                        text = "${EQ_NODE_LABELS[selectedBand]} ${formatDbPlain(safeBands[selectedBand])}",
                        color = activeNodeColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                // Inner #0F0F11 chart box
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(216.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(LabWellBg)
                        .padding(start = 8.dp, end = 12.dp, top = 12.dp, bottom = 10.dp),
                ) {
                    Column(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier
                                    .width(24.dp)
                                    .fillMaxHeight(),
                                verticalArrangement = Arrangement.SpaceBetween,
                                horizontalAlignment = Alignment.End,
                            ) {
                                listOf("+12", "+6", "0", "-6", "-12").forEach { tick ->
                                    Text(
                                        text = tick,
                                        color = Color(0xFF6E6E73),
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Canvas(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .pointerInput(eqActive) {
                                        if (!eqActive) return@pointerInput
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false)
                                            val padX = 10.dp.toPx()
                                            val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
                                            val topY = size.height * 0.04f
                                            val botY = size.height * 0.96f
                                            val midY = (topY + botY) / 2f
                                            val halfSpan = ((botY - topY) / 2f).coerceAtLeast(1f)

                                            // Snap to nearest band node on down
                                            val rawIdx = ((down.position.x - padX) / usableW * 9f).roundToInt().coerceIn(0, 9)
                                            selectedBand = rawIdx
                                            val bandIdx = rawIdx

                                            fun updateFromY(py: Float) {
                                                val db = ((midY - py) / halfSpan * 12f).coerceIn(-12f, 12f)
                                                activePreset = "Custom"
                                                val updated = currentSafeBands.toMutableList()
                                                updated[bandIdx] = (db * 2f).roundToInt() / 2f
                                                currentOnBandsChange(updated)
                                            }
                                            updateFromY(down.position.y)
                                            drag(down.id) { change ->
                                                change.consume()
                                                updateFromY(change.position.y)
                                            }
                                        }
                                    },
                            ) {
                                val topY = size.height * 0.04f
                                val botY = size.height * 0.96f
                                val midY = (topY + botY) / 2f
                                val halfSpan = (botY - topY) / 2f
                                val padX = 10.dp.toPx()
                                val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
                                val stepX = usableW / 9f
                                val hairline = 1.dp.toPx()

                                // Horizontal hairlines (+12, +6, 0, -6, -12)
                                for (step in 0..4) {
                                    val y = topY + (botY - topY) * (step / 4f)
                                    drawLine(
                                        color = if (step == 2) Color(0xFF2E2E32) else EqGridLineColor,
                                        start = Offset(0f, y),
                                        end = Offset(size.width, y),
                                        strokeWidth = hairline,
                                    )
                                }

                                // Vertical hairlines
                                for (i in 0..9) {
                                    val x = padX + i * stepX
                                    drawLine(
                                        color = EqGridLineColor,
                                        start = Offset(x, topY),
                                        end = Offset(x, botY),
                                        strokeWidth = hairline,
                                    )
                                }

                                val pts = safeBands.mapIndexed { i, db ->
                                    Offset(
                                        x = padX + i * stepX,
                                        y = midY - (db / 12f) * halfSpan,
                                    )
                                }

                                // Smooth white connecting spline
                                val curve = Path().apply {
                                    moveTo(pts.first().x, pts.first().y)
                                    for (i in 0 until pts.lastIndex) {
                                        val p0 = pts[i]
                                        val p1 = pts[i + 1]
                                        val cx = (p0.x + p1.x) / 2f
                                        cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                                    }
                                }
                                drawPath(
                                    path = curve,
                                    color = if (eqActive) Color.White else Color.White.copy(alpha = 0.32f),
                                    style = Stroke(
                                        width = 2.4.dp.toPx(),
                                        cap = StrokeCap.Round,
                                        join = StrokeJoin.Round,
                                    ),
                                )

                                // Solid colored nodes with crisp black ring; active node has large translucent halo
                                pts.forEachIndexed { i, p ->
                                    val nodeColor = EQ_NODE_COLORS[i]
                                    val isSelected = i == currentSelectedBand
                                    val alpha = if (eqActive) 1f else 0.36f
                                    if (isSelected) {
                                        drawCircle(
                                            color = nodeColor.copy(alpha = 0.24f * alpha),
                                            radius = 18.dp.toPx(),
                                            center = p,
                                        )
                                        drawCircle(
                                            color = Color.White.copy(alpha = alpha),
                                            radius = 9.dp.toPx(),
                                            center = p,
                                            style = Stroke(width = 1.6.dp.toPx()),
                                        )
                                    }
                                    drawCircle(
                                        color = LabWellBg,
                                        radius = if (isSelected) 7.5.dp.toPx() else 6.5.dp.toPx(),
                                        center = p,
                                    )
                                    drawCircle(
                                        color = nodeColor.copy(alpha = alpha),
                                        radius = if (isSelected) 6.dp.toPx() else 4.8.dp.toPx(),
                                        center = p,
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(6.dp))
                        // Bottom frequency axis (20..20k)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 32.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            EQ_AXIS_LABELS.forEach { freq ->
                                Text(
                                    text = freq,
                                    color = Color(0xFF6E6E73),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "Drag a node to shape the sound · select a band below to fine-tune",
                    color = LabMutedText,
                    fontSize = 12.sp,
                )
            }
        }

        // Inverted white active pill node selector strip (• 31Hz) matching eq_graph.jpg
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            EQ_NODE_LABELS.forEachIndexed { idx, freqLabel ->
                val isSelected = idx == selectedBand
                val nodeColor = EQ_NODE_COLORS[idx]
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (isSelected) Color.White else LabCardBg)
                        .clickable { selectedBand = idx }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(nodeColor),
                    )
                    Text(
                        text = freqLabel,
                        color = if (isSelected) Color.Black else Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // Active node detail card matching eq_graph.jpg ("31Hz node")
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(LabCardRadius))
                .background(LabCardBg)
                .padding(18.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(activeNodeColor),
                        )
                        Text(
                            text = "${EQ_NODE_LABELS[selectedBand]} node",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = formatSignedDb(safeBands[selectedBand]),
                        color = activeNodeColor,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                CapsuleSliderRow(
                    label = "GAIN",
                    valueText = formatDbPlain(safeBands[selectedBand]),
                    value = safeBands[selectedBand],
                    valueRange = -12f..12f,
                    enabled = eqActive,
                    activeColor = Color.White,
                    onValueChange = { nv ->
                        activePreset = "Custom"
                        val updated = safeBands.toMutableList()
                        updated[selectedBand] = (nv * 2f).roundToInt() / 2f
                        onBandsChange(updated)
                    },
                )
            }
        }

        // Sleek 10-band vertical thumbless capsule mixer (replaces clunky Material Sliders)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(LabCardRadius))
                .background(LabCardBg)
                .padding(horizontal = 14.dp, vertical = 16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                EQ_LABELS.forEachIndexed { idx, label ->
                    val v = safeBands[idx]
                    val bandColor = EQ_NODE_COLORS[idx]
                    val isSelected = idx == selectedBand
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { selectedBand = idx },
                    ) {
                        Text(
                            text = formatSignedInt(v),
                            color = if (isSelected) bandColor else LabMutedText,
                            fontSize = 10.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        )
                        Spacer(Modifier.height(6.dp))
                        VerticalCapsuleBar(
                            value = v,
                            enabled = eqActive,
                            accentColor = if (isSelected) bandColor else Color.White,
                            onValueChange = { nv ->
                                activePreset = "Custom"
                                selectedBand = idx
                                val updated = safeBands.toMutableList()
                                updated[idx] = (nv * 2f).roundToInt() / 2f
                                onBandsChange(updated)
                            },
                            modifier = Modifier.height(112.dp),
                        )
                        Spacer(Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(bandColor.copy(alpha = if (eqActive) 1f else 0.35f)),
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = label,
                            color = if (isSelected) Color.White else LabMutedText,
                            fontSize = 10.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        )
                    }
                }
            }
        }

        // Hold to A/B Audition Original Sound
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(50))
                .background(if (holdingAb) Color.White else LabCardBg)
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
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (holdingAb) "Auditioning Original (Dry)" else "Hold to A/B Audition Original Sound",
                color = if (holdingAb) Color.Black else Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }

        // AutoEq Headphone Picker
        if (autoEqService != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(LabCardRadius))
                    .background(LabCardBg)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SectionEyebrow("AUTOEQ HEADPHONE DATABASE")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = autoEqQuery,
                        onValueChange = { autoEqQuery = it },
                        placeholder = { Text("Sony WH-1000XM4, HD 600...", color = LabMutedText, fontSize = 12.sp) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color(0xFF48484C),
                            unfocusedBorderColor = Color(0xFF2E2E32),
                            focusedContainerColor = LabWellBg,
                            unfocusedContainerColor = LabWellBg,
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f),
                    )
                    PillButton(
                        label = "Find",
                        active = true,
                        onClick = {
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
                        },
                    )
                }
                autoEqStatus?.let {
                    Text(it, color = LabMutedText, fontSize = 11.sp)
                }
                if (autoEqResults.isNotEmpty()) {
                    autoEqResults.forEach { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(LabWellBg)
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
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(entry.name, color = Color.White, fontSize = 12.sp)
                            Text("Apply", color = LabSecondaryText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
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
                                .clip(RoundedCornerShape(14.dp))
                                .background(LabWellBg)
                                .clickable {
                                    activePreset = profile.name
                                    onBandsChange(profile.bandsDb)
                                    autoEqStatus = "Applied offline profile: ${profile.name}"
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(profile.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                Text(profile.source, color = LabMutedText, fontSize = 10.sp)
                            }
                            Text(
                                text = if (activePreset == profile.name) "Active" else "Offline",
                                color = if (activePreset == profile.name) LabStatusGreen else LabSecondaryText,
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
private fun VerticalCapsuleBar(
    value: Float,
    enabled: Boolean,
    accentColor: Color,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val norm = (value / 12f).coerceIn(-1f, 1f)

    Box(
        modifier = modifier
            .width(24.dp)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val h = size.height.coerceAtLeast(1).toFloat()
                    fun emit(py: Float) {
                        val db = ((0.5f - py / h) * 24f).coerceIn(-12f, 12f)
                        currentOnValueChange(db)
                    }
                    emit(down.position.y)
                    drag(down.id) { change ->
                        change.consume()
                        emit(change.position.y)
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .width(6.dp)
                .fillMaxHeight(),
        ) {
            val r = CornerRadius(size.width / 2f, size.width / 2f)
            val midY = size.height / 2f
            drawRoundRect(
                color = if (enabled) LabTrackOff else LabTrackOff.copy(alpha = 0.5f),
                cornerRadius = r,
            )
            // Center zero marker
            drawLine(
                color = Color(0xFF5A5A60),
                start = Offset(0f, midY),
                end = Offset(size.width, midY),
                strokeWidth = 1.dp.toPx(),
            )
            val barH = abs(norm) * midY
            if (barH > 1f) {
                val topY = if (norm >= 0f) midY - barH else midY
                drawRoundRect(
                    color = if (enabled) accentColor else accentColor.copy(alpha = 0.35f),
                    topLeft = Offset(0f, topY),
                    size = Size(size.width, barH),
                    cornerRadius = r,
                )
            }
        }
    }
}

private fun formatDbPlain(value: Float): String {
    val tenths = (value * 10f).roundToInt()
    val sign = if (tenths < 0) "-" else ""
    val absT = abs(tenths)
    return "$sign${absT / 10}.${absT % 10} dB"
}

private fun formatSignedInt(value: Float): String {
    val rounded = value.roundToInt()
    return if (rounded > 0) "+$rounded" else "$rounded"
}

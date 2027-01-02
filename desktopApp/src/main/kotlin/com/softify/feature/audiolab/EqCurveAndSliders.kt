package com.softify.feature.audiolab

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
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
import androidx.compose.ui.graphics.Brush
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
private val EQ_AXIS_LABELS = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")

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

private val EqGridLineColor = Color(0xFF202028)
private val EqZeroLineColor = Color(0xFF2D2D38)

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
        // Preset pills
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

        // Main Frequency Response graph card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(LabCardRadius))
                .background(LabCardBg)
                .border(1.dp, LabCardBorder, RoundedCornerShape(LabCardRadius))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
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
                    letterSpacing = 1.2.sp,
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(LabWellBg)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(activeNodeColor),
                    )
                    Text(
                        text = "${EQ_NODE_LABELS[selectedBand]}  ${formatDbPlain(safeBands[selectedBand])}",
                        color = activeNodeColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            // Inner #0E0E12 chart chamber
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(184.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(LabWellBg)
                    .padding(start = 10.dp, end = 14.dp, top = 14.dp, bottom = 12.dp),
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
                                .width(26.dp)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.End,
                        ) {
                            listOf("+12", "+6", "0", "-6", "-12").forEach { tick ->
                                Text(
                                    text = tick,
                                    color = LabMutedText,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Canvas(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .pointerInput(eqActive) {
                                    if (!eqActive) return@pointerInput
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        val padX = 12.dp.toPx()
                                        val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
                                        val topY = size.height * 0.04f
                                        val botY = size.height * 0.96f
                                        val midY = (topY + botY) / 2f
                                        val halfSpan = ((botY - topY) / 2f).coerceAtLeast(1f)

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
                            val padX = 12.dp.toPx()
                            val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
                            val stepX = usableW / 9f
                            val hairline = 1.dp.toPx()

                            for (step in 0..4) {
                                val y = topY + (botY - topY) * (step / 4f)
                                drawLine(
                                    color = if (step == 2) EqZeroLineColor else EqGridLineColor,
                                    start = Offset(0f, y),
                                    end = Offset(size.width, y),
                                    strokeWidth = hairline,
                                )
                            }

                            for (i in 0..9) {
                                val x = padX + i * stepX
                                val isSel = i == currentSelectedBand
                                drawLine(
                                    color = if (isSel && eqActive) EQ_NODE_COLORS[i].copy(alpha = 0.28f) else EqGridLineColor,
                                    start = Offset(x, topY),
                                    end = Offset(x, botY),
                                    strokeWidth = if (isSel && eqActive) 1.4.dp.toPx() else hairline,
                                )
                            }

                            val pts = safeBands.mapIndexed { i, db ->
                                Offset(
                                    x = padX + i * stepX,
                                    y = midY - (db / 12f) * halfSpan,
                                )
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

                            // Soft studio fill below spline for refined depth
                            val fillPath = Path().apply {
                                addPath(curve)
                                lineTo(pts.last().x, botY)
                                lineTo(pts.first().x, botY)
                                close()
                            }
                            drawPath(
                                path = fillPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        LabTextPrimary.copy(alpha = if (eqActive) 0.08f else 0.025f),
                                        Color.Transparent,
                                    ),
                                    startY = topY,
                                    endY = botY,
                                ),
                            )

                            drawPath(
                                path = curve,
                                color = if (eqActive) LabTextPrimary else LabTextPrimary.copy(alpha = 0.3f),
                                style = Stroke(
                                    width = 2.4.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round,
                                ),
                            )

                            pts.forEachIndexed { i, p ->
                                val nodeColor = EQ_NODE_COLORS[i]
                                val isSelected = i == currentSelectedBand
                                val alpha = if (eqActive) 1f else 0.34f
                                if (isSelected) {
                                    drawCircle(
                                        color = nodeColor.copy(alpha = 0.22f * alpha),
                                        radius = 18.dp.toPx(),
                                        center = p,
                                    )
                                    drawCircle(
                                        color = LabTextPrimary.copy(alpha = 0.9f * alpha),
                                        radius = 9.5.dp.toPx(),
                                        center = p,
                                        style = Stroke(width = 1.5.dp.toPx()),
                                    )
                                }
                                drawCircle(
                                    color = LabWellBg,
                                    radius = if (isSelected) 7.5.dp.toPx() else 6.5.dp.toPx(),
                                    center = p,
                                )
                                drawCircle(
                                    color = nodeColor.copy(alpha = alpha),
                                    radius = if (isSelected) 5.8.dp.toPx() else 4.6.dp.toPx(),
                                    center = p,
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 36.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        EQ_AXIS_LABELS.forEach { freq ->
                            Text(
                                text = freq,
                                color = LabMutedText,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }

            Text(
                text = "Drag any node vertically to shape gain · pick a band below for fine trim",
                color = LabMutedText,
                fontSize = 12.sp,
            )
        }

        // Inverted white active pill node selector strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            EQ_NODE_LABELS.forEachIndexed { idx, freqLabel ->
                val isSelected = idx == selectedBand
                val nodeColor = EQ_NODE_COLORS[idx]
                val interactionSource = remember { MutableInteractionSource() }
                val isHovered by interactionSource.collectIsHoveredAsState()
                val bg by animateColorAsState(
                    targetValue = when {
                        isSelected -> LabTextPrimary
                        isHovered -> LabElevatedBg
                        else -> LabCardBg
                    },
                    animationSpec = tween(140),
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(bg)
                        .hoverable(interactionSource)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = { selectedBand = idx },
                        )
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
                        color = if (isSelected) LabSheetBg else LabTextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // Active node detail card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(LabCardRadius))
                .background(LabCardBg)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(activeNodeColor),
                    )
                    Text(
                        text = "${EQ_NODE_LABELS[selectedBand]} band",
                        color = LabTextPrimary,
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
                activeColor = activeNodeColor,
                onValueChange = { nv ->
                    activePreset = "Custom"
                    val updated = safeBands.toMutableList()
                    updated[selectedBand] = (nv * 2f).roundToInt() / 2f
                    onBandsChange(updated)
                },
            )
        }

        // 10-band vertical thumbless capsule mixer
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(LabCardRadius))
                .background(LabCardBg)
                .padding(horizontal = 16.dp, vertical = 18.dp),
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
                            accentColor = if (isSelected) bandColor else LabTextPrimary,
                            onValueChange = { nv ->
                                activePreset = "Custom"
                                selectedBand = idx
                                val updated = safeBands.toMutableList()
                                updated[idx] = (nv * 2f).roundToInt() / 2f
                                onBandsChange(updated)
                            },
                            modifier = Modifier.height(116.dp),
                        )
                        Spacer(Modifier.height(7.dp))
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(bandColor.copy(alpha = if (eqActive) 1f else 0.3f)),
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = label,
                            color = if (isSelected) LabTextPrimary else LabMutedText,
                            fontSize = 10.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        )
                    }
                }
            }
        }

        // Hold to A/B Audition Original Sound
        val abInteraction = remember { MutableInteractionSource() }
        val abHovered by abInteraction.collectIsHoveredAsState()
        val abBg by animateColorAsState(
            targetValue = when {
                holdingAb -> LabTextPrimary
                abHovered -> LabElevatedBg
                else -> LabCardBg
            },
            animationSpec = tween(120),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(50))
                .background(abBg)
                .hoverable(abInteraction)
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
                .padding(vertical = 13.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (holdingAb) "Auditioning Original (Dry)" else "Hold to A/B Audition Original Sound",
                color = if (holdingAb) LabSheetBg else LabTextPrimary,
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
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SectionEyebrow("AUTOEQ HEADPHONE DATABASE")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = autoEqQuery,
                        onValueChange = { autoEqQuery = it },
                        placeholder = {
                            Text("Sony WH-1000XM4, HD 600...", color = LabMutedText, fontSize = 12.sp)
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = LabTextPrimary,
                            unfocusedTextColor = LabTextPrimary,
                            cursorColor = LabTextPrimary,
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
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
                    Text(it, color = LabSecondaryText, fontSize = 11.sp)
                }
                if (autoEqResults.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        autoEqResults.forEach { entry ->
                            AutoEqRow(
                                title = entry.name,
                                subtitle = null,
                                actionLabel = "Apply",
                                active = activePreset == entry.name,
                                onClick = {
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
                                },
                            )
                        }
                    }
                } else {
                    val q = autoEqQuery.trim().lowercase()
                    val filteredOffline = OFFLINE_HEADPHONE_PROFILES.filter {
                        q.isEmpty() || it.name.lowercase().contains(q) || it.source.lowercase().contains(q)
                    }.ifEmpty { OFFLINE_HEADPHONE_PROFILES }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        filteredOffline.forEach { profile ->
                            val isActive = activePreset == profile.name
                            AutoEqRow(
                                title = profile.name,
                                subtitle = profile.source,
                                actionLabel = if (isActive) "Active" else "Offline",
                                active = isActive,
                                onClick = {
                                    activePreset = profile.name
                                    onBandsChange(profile.bandsDb)
                                    autoEqStatus = "Applied offline profile: ${profile.name}"
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AutoEqRow(
    title: String,
    subtitle: String?,
    actionLabel: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val bg by animateColorAsState(
        targetValue = if (isHovered) Color(0xFF191920) else LabWellBg,
        animationSpec = tween(130),
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .hoverable(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, color = LabTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            if (subtitle != null) {
                Text(subtitle, color = LabMutedText, fontSize = 11.sp)
            }
        }
        Text(
            text = actionLabel,
            color = if (active) LabStatusGreen else LabSecondaryText,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
        )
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
            .width(26.dp)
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
                color = if (enabled) LabTrackOff else LabTrackOff.copy(alpha = 0.48f),
                cornerRadius = r,
            )
            drawLine(
                color = Color(0xFF4C4C58),
                start = Offset(0f, midY),
                end = Offset(size.width, midY),
                strokeWidth = 1.dp.toPx(),
            )
            val barH = abs(norm) * midY
            if (barH > 1f) {
                val topY = if (norm >= 0f) midY - barH else midY
                drawRoundRect(
                    color = if (enabled) accentColor else accentColor.copy(alpha = 0.34f),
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

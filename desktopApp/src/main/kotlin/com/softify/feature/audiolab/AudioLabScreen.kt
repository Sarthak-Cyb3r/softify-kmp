package com.softify.feature.audiolab

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.softify.core.design.AudioLabPalette
import com.softify.core.model.AudioLabConfig
import com.softify.core.model.EightDPreset
import com.softify.core.model.ReverbPreset
import com.softify.core.native.EngineTelemetry
import com.softify.data.autoeq.AutoEqService
import com.softify.data.resolvers.ServerProbeResult
import com.softify.data.resolvers.ServerProbeStatus
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

private val HubCardBg = Color(0xFF161616)
private val HubCardBorder = Color(0x1FFFFFFF)
private val HubCardRadius = 22.dp
private val StatusGreen = Color(0xFF4ADE80)
private val StatusAmber = Color(0xFFFACC15)
private val StatusOrange = Color(0xFFFB923C)
private val StatusRed = Color(0xFFFB7185)
private val MutedText = Color(0xFF8E8E93)

private enum class LabPage(val label: String) {
    HUB("Hub"),
    EQUALIZER("Equalizer"),
    FX("Audio FX"),
    TRANSITION("Transition"),
    SIGNAL("Audio Pass"),
}

private data class SignalCheckRow(
    val label: String,
    val value: String,
    val healthy: Boolean,
)

@Composable
fun AudioLabScreen(
    config: AudioLabConfig,
    monochromeServers: List<String>,
    onConfigChange: (AudioLabConfig) -> Unit,
    onAddServer: (String) -> Unit,
    onRemoveServer: (String) -> Unit,
    autoEqService: AutoEqService? = null,
    onAuditionOriginalChange: (Boolean) -> Unit = {},
    telemetry: EngineTelemetry? = null,
    onProbeServer: (suspend (String) -> ServerProbeResult)? = null,
) {
    var page by remember { mutableStateOf(LabPage.HUB) }
    var serverInput by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    var probeResults by remember { mutableStateOf<Map<String, ServerProbeResult>>(emptyMap()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AudioLabPalette.Canvas)
            .padding(horizontal = 24.dp, vertical = 20.dp),
    ) {
        // Top header + pill tabs matching Mochy Music v10.5.0
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Audio Lab", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            if (config.bitPerfect) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(StatusGreen.copy(alpha = 0.14f))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "BIT-PERFECT",
                        color = StatusGreen,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LabPage.entries.forEach { tab ->
                PillButton(label = tab.label, active = page == tab, onClick = { page = tab })
            }
        }
        Spacer(Modifier.height(18.dp))

        AnimatedContent(
            targetState = page,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
            modifier = Modifier.weight(1f),
        ) { current ->
            when (current) {
                LabPage.HUB -> LabHubView(config = config, onSelect = { page = it })

                LabPage.EQUALIZER -> LazyColumn(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    item {
                        BentoCard(
                            title = "Equalizer",
                            enabled = config.eqEnabled,
                            onToggle = { onConfigChange(config.copy(eqEnabled = it)) },
                        ) {
                            EqCurveAndSliders(
                                enabled = config.eqEnabled,
                                bandsDb = config.eqBandsDb,
                                onBandsChange = { updated -> onConfigChange(config.copy(eqBandsDb = updated)) },
                                onAuditionOriginalChange = onAuditionOriginalChange,
                                autoEqService = autoEqService,
                            )
                        }
                    }
                    item {
                        BentoCard(title = "Preamp", enabled = true, onToggle = {}, showToggle = false) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Gain", color = AudioLabPalette.PillInactiveFg, fontSize = 12.sp)
                                Text(
                                    text = formatSignedDb(config.preampDb),
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Slider(
                                value = config.preampDb,
                                valueRange = -12f..12f,
                                onValueChange = { onConfigChange(config.copy(preampDb = it)) },
                                colors = whiteSliderColors(),
                            )
                        }
                    }
                }

                LabPage.FX -> LazyColumn(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    item {
                        val activeList = activeFxLabels(config)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            Column {
                                Text("Audio", color = MutedText, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                                Text("FX", color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.Black, lineHeight = 46.sp)
                            }
                            if (activeList.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(StatusGreen.copy(alpha = 0.14f))
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                ) {
                                    Text(
                                        text = "${activeList.size} ACTIVE",
                                        color = StatusGreen,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.6.sp,
                                    )
                                }
                            }
                        }
                    }
                    item {
                        BentoCard(
                            title = "3D Sims",
                            enabled = config.widening3dEnabled,
                            onToggle = { onConfigChange(config.copy(widening3dEnabled = it)) },
                        ) {
                            ThreeDSimsCubeCanvas(enabled = config.widening3dEnabled, widthPct = config.spatialWidthPct)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Stage width", color = AudioLabPalette.PillInactiveFg, fontSize = 12.sp)
                                Text("${config.spatialWidthPct}%", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Slider(
                                value = config.spatialWidthPct.toFloat(),
                                valueRange = 0f..100f,
                                onValueChange = { onConfigChange(config.copy(spatialWidthPct = it.toInt())) },
                                colors = whiteSliderColors(),
                            )
                        }
                    }
                    item {
                        BentoCard(
                            title = "Reverb",
                            enabled = config.reverbEnabled,
                            onToggle = { onConfigChange(config.copy(reverbEnabled = it)) },
                        ) {
                            Text(
                                text = "${ReverbPreset.entries.size} spaces · Room ${config.reverbPreset.roomPct}% · Damp ${config.reverbPreset.dampPct}%",
                                color = MutedText,
                                fontSize = 12.sp,
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                for (preset in ReverbPreset.entries) {
                                    PillButton(
                                        label = preset.name.lowercase().replaceFirstChar { it.uppercase() },
                                        active = config.reverbPreset == preset,
                                        onClick = {
                                            onConfigChange(
                                                config.copy(
                                                    reverbPreset = preset,
                                                    reverbMixPct = preset.mixPct,
                                                ),
                                            )
                                        },
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(AudioLabPalette.WellRadius))
                                    .background(AudioLabPalette.Well)
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                            ) {
                                Column {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Mix", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                        Text("${config.reverbMixPct}%", color = AudioLabPalette.PillInactiveFg, fontSize = 13.sp)
                                    }
                                    Slider(
                                        value = config.reverbMixPct.toFloat(),
                                        valueRange = 0f..100f,
                                        onValueChange = { onConfigChange(config.copy(reverbMixPct = it.toInt())) },
                                        colors = whiteSliderColors(),
                                    )
                                }
                            }
                        }
                    }
                    item {
                        BentoCard(
                            title = "8D Audio",
                            enabled = config.eightDEnabled,
                            onToggle = { onConfigChange(config.copy(eightDEnabled = it)) },
                        ) {
                            Text("Rotating spatial sound that moves around you", color = AudioLabPalette.PillInactiveFg, fontSize = 12.sp)
                            Spacer(Modifier.height(6.dp))
                            EightDOrbitCanvas(enabled = config.eightDEnabled, speedHz = config.eightDSpeedHz)
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                for (preset in EightDPreset.entries) {
                                    PillButton(
                                        label = preset.name.lowercase().replaceFirstChar { it.uppercase() },
                                        active = config.eightDPreset == preset,
                                        onClick = {
                                            onConfigChange(
                                                config.copy(
                                                    eightDPreset = preset,
                                                    eightDSpeedHz = preset.speedHz,
                                                ),
                                            )
                                        },
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Rotation speed", color = AudioLabPalette.PillInactiveFg, fontSize = 12.sp)
                                Text(formatHz(config.eightDSpeedHz), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Slider(
                                value = config.eightDSpeedHz,
                                valueRange = 0.05f..0.5f,
                                onValueChange = { onConfigChange(config.copy(eightDSpeedHz = it)) },
                                colors = whiteSliderColors(),
                            )
                        }
                    }
                    item { DolbyAndExtrasCards(config = config, onConfigChange = onConfigChange) }
                    item {
                        BentoCard(
                            title = "Mono Audio",
                            enabled = config.monoEnabled,
                            onToggle = { onConfigChange(config.copy(monoEnabled = it)) },
                        ) {
                            Text("Combines left and right channels into one signal", color = AudioLabPalette.PillInactiveFg, fontSize = 12.sp)
                        }
                    }
                }

                LabPage.TRANSITION -> LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    item {
                        Text(
                            text = "Music transitions",
                            color = MutedText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = 2.dp),
                        )
                    }
                    item {
                        BentoCard(
                            title = "Gapless playback",
                            enabled = config.gapless && config.crossfadeMs == 0,
                            onToggle = { enableGapless ->
                                onConfigChange(
                                    config.copy(
                                        gapless = true,
                                        crossfadeMs = if (enableGapless) 0 else 6000,
                                    ),
                                )
                            },
                        ) {
                            Text("Seamless album flow without crossfade", color = AudioLabPalette.PillInactiveFg, fontSize = 12.sp)
                        }
                    }
                    item {
                        val modes = listOf(
                            0 to "Gapless",
                            3000 to "Short (3s)",
                            6000 to "CrossMix (6s)",
                            10000 to "Long (10s)",
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            modes.forEach { (ms, label) ->
                                val selected = config.crossfadeMs == ms
                                TransitionOptionCard(
                                    title = label,
                                    subtitle = if (ms == 0) {
                                        "Zero overlap · preserve track boundaries"
                                    } else {
                                        "Equal-power vocal-overlap S-curve with bass cut"
                                    },
                                    selected = selected,
                                    isCrossMix = ms > 0,
                                    onClick = { onConfigChange(config.copy(crossfadeMs = ms, gapless = true)) },
                                )
                            }
                        }
                    }
                }

                LabPage.SIGNAL -> SignalPathView(
                    config = config,
                    telemetry = telemetry,
                    monochromeServers = monochromeServers,
                    probeResults = probeResults,
                    serverInput = serverInput,
                    onServerInputChange = { serverInput = it },
                    onConfigChange = onConfigChange,
                    onAddServer = {
                        if (serverInput.startsWith("http")) {
                            onAddServer(serverInput)
                            serverInput = ""
                        }
                    },
                    onRemoveServer = onRemoveServer,
                    onProbeServer = onProbeServer?.let { prober ->
                        { url ->
                            scope.launch {
                                val res = prober(url)
                                probeResults = probeResults + (url to res)
                            }
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun LabHubView(config: AudioLabConfig, onSelect: (LabPage) -> Unit) {
    val eqCustomized = config.eqEnabled && config.eqBandsDb.any { abs(it) > 0.05f }
    val eqStatusText = when {
        eqCustomized -> "CUSTOM"
        config.eqEnabled -> "ON"
        else -> "OFF"
    }

    val activeFx = activeFxLabels(config)
    val fxSubtitle = when {
        activeFx.isEmpty() -> "OFF"
        activeFx.size <= 2 -> activeFx.joinToString(", ")
        else -> "${activeFx[0]}, ${activeFx[1]} and ${activeFx.size - 2} more"
    }

    val transitionText = if (config.crossfadeMs > 0) "CROSSMIX" else "GAPLESS"
    val audioPassText = if (config.bitPerfect) "BIT-PERFECT" else "NOT CONNECTED"

    LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // 1. Equalizer
        item {
            MochyHubCard(
                title = "Equalizer",
                statusText = eqStatusText,
                active = config.eqEnabled,
                onClick = { onSelect(LabPage.EQUALIZER) },
                art = {
                    EqualizerLineArt(
                        active = config.eqEnabled,
                        modifier = Modifier
                            .width(86.dp)
                            .height(54.dp),
                    )
                },
            )
        }
        // 2. Audio Effect with bold translucent "FX" watermark
        item {
            MochyHubCard(
                title = "Audio Effect",
                statusText = fxSubtitle,
                active = activeFx.isNotEmpty(),
                onClick = { onSelect(LabPage.FX) },
                art = {
                    Text(
                        text = "FX",
                        color = Color.White.copy(alpha = 0.09f),
                        fontSize = 62.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-2).sp,
                        modifier = Modifier.offset(x = 6.dp, y = 4.dp),
                    )
                },
            )
        }
        // 3. Transition with right-aligned intersecting waveform art
        item {
            MochyHubCard(
                title = "Transition",
                statusText = transitionText,
                active = config.crossfadeMs > 0,
                onClick = { onSelect(LabPage.TRANSITION) },
                art = {
                    WaveformXArt(
                        active = config.crossfadeMs > 0,
                        modifier = Modifier
                            .width(96.dp)
                            .height(50.dp),
                    )
                },
            )
        }
        // 4. Audio Pass with right-aligned USB icon
        item {
            MochyHubCard(
                title = "Audio Pass",
                statusText = audioPassText,
                active = config.bitPerfect,
                onClick = { onSelect(LabPage.SIGNAL) },
                art = {
                    Icon(
                        imageVector = Icons.Rounded.Usb,
                        contentDescription = null,
                        tint = if (config.bitPerfect) StatusGreen.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.14f),
                        modifier = Modifier
                            .size(64.dp)
                            .offset(x = 6.dp, y = 2.dp),
                    )
                },
            )
        }
    }
}

@Composable
private fun MochyHubCard(
    title: String,
    statusText: String,
    active: Boolean,
    onClick: () -> Unit,
    art: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(96.dp)
            .clip(RoundedCornerShape(HubCardRadius))
            .background(HubCardBg)
            .border(1.dp, HubCardBorder, RoundedCornerShape(HubCardRadius))
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp),
    ) {
        Box(
            modifier = Modifier.align(Alignment.CenterEnd),
            contentAlignment = Alignment.Center,
        ) {
            art()
        }
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxWidth(0.72f),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (active) StatusGreen else Color(0xFF5A5A60)),
                )
                Text(
                    text = statusText,
                    color = if (active) StatusGreen else MutedText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun EqualizerLineArt(active: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val barCount = 5
        val spacing = size.width / (barCount + 1)
        val heights = listOf(0.55f, 0.85f, 0.42f, 0.72f, 0.35f)
        val trackColor = Color.White.copy(alpha = 0.12f)
        val knobColor = if (active) StatusGreen.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.25f)
        for (i in 0 until barCount) {
            val x = spacing * (i + 1)
            drawLine(
                color = trackColor,
                start = Offset(x, 6f),
                end = Offset(x, size.height - 6f),
                strokeWidth = 3f,
                cap = StrokeCap.Round,
            )
            val cy = size.height * (1f - heights[i])
            drawCircle(color = knobColor, radius = 5.5f, center = Offset(x, cy))
        }
    }
}

@Composable
private fun WaveformXArt(active: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val colorA = Color.White.copy(alpha = if (active) 0.34f else 0.14f)
        val colorB = if (active) StatusGreen.copy(alpha = 0.38f) else Color.White.copy(alpha = 0.10f)
        val pathA = Path()
        val pathB = Path()
        val steps = 32
        for (i in 0..steps) {
            val t = i.toFloat() / steps
            val x = t * w
            val yA = h * (0.18f + t * 0.64f) + sin(t * 14f) * (1f - t) * 5f
            val yB = h * (0.82f - t * 0.64f) + sin(t * 14f + 1.5f) * t * 5f
            if (i == 0) {
                pathA.moveTo(x, yA)
                pathB.moveTo(x, yB)
            } else {
                pathA.lineTo(x, yA)
                pathB.lineTo(x, yB)
            }
        }
        drawPath(pathA, color = colorA, style = Stroke(width = 2.6f, cap = StrokeCap.Round))
        drawPath(pathB, color = colorB, style = Stroke(width = 2.6f, cap = StrokeCap.Round))
    }
}

@Composable
private fun TransitionOptionCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    isCrossMix: Boolean,
    onClick: () -> Unit,
) {
    val borderColor = if (selected) Color(0x40FFFFFF) else HubCardBorder
    val bgColor = if (selected) Color(0xFF1E1E22) else HubCardBg
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(HubCardRadius))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(HubCardRadius))
            .clickable(onClick = onClick)
            .padding(18.dp),
    ) {
        if (isCrossMix) {
            WaveformXArt(
                active = selected,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(92.dp)
                    .height(42.dp)
                    .alpha(0.75f),
            )
        }
        Column(
            modifier = Modifier.fillMaxWidth(0.72f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                if (selected) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = "SELECTED",
                            color = Color.Black,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp,
                        )
                    }
                }
            }
            Text(subtitle, color = MutedText, fontSize = 12.sp)
        }
    }
}

@Composable
private fun SignalPathView(
    config: AudioLabConfig,
    telemetry: EngineTelemetry?,
    monochromeServers: List<String>,
    probeResults: Map<String, ServerProbeResult>,
    serverInput: String,
    onServerInputChange: (String) -> Unit,
    onConfigChange: (AudioLabConfig) -> Unit,
    onAddServer: () -> Unit,
    onRemoveServer: (String) -> Unit,
    onProbeServer: ((String) -> Unit)?,
) {
    val activeFx = activeFxLabels(config)
    val eqActiveAndNonFlat = config.eqEnabled && config.eqBandsDb.any { abs(it) > 0.05f }
    val reachableCount = monochromeServers.count { probeResults[it]?.status == ServerProbeStatus.REACHABLE }

    // Real dynamic Signal Integrity score (0..100)
    val score = computeSignalIntegrityScore(
        config = config,
        activeFxCount = activeFx.size,
        eqNonFlat = eqActiveAndNonFlat,
        hasServers = monochromeServers.isNotEmpty(),
        hasReachableServer = reachableCount > 0,
    )
    val scoreColor = when {
        score >= 80 -> StatusGreen
        score >= 50 -> StatusAmber
        else -> StatusOrange
    }

    val checks = listOf(
        SignalCheckRow(
            label = "Path",
            value = if (config.bitPerfect) "Bit-Perfect Passthrough" else "Rust sfy-dsp Pipeline",
            healthy = config.bitPerfect,
        ),
        SignalCheckRow(
            label = "Source",
            value = when {
                reachableCount > 0 -> "FLAC (Monochrome · $reachableCount online)"
                monochromeServers.isNotEmpty() -> "FLAC (${monochromeServers.size} configured) → AAC/YT"
                else -> "Lossy fallback (320k AAC / YT Music)"
            },
            healthy = reachableCount > 0,
        ),
        SignalCheckRow(
            label = "Effects",
            value = when {
                config.bitPerfect -> "Bypassed (pure output)"
                !eqActiveAndNonFlat && activeFx.isEmpty() -> "Transparent (0 active)"
                else -> buildList {
                    if (eqActiveAndNonFlat) add("EQ (${config.eqBandsDb.size}-band)")
                    addAll(activeFx)
                }.joinToString(", ")
            },
            healthy = config.bitPerfect || (!eqActiveAndNonFlat && activeFx.isEmpty()),
        ),
        SignalCheckRow(
            label = "Limiter",
            value = when {
                config.bitPerfect -> "Bypassed"
                config.loudnessNorm -> "Normalization modifies dynamics"
                config.preampDb > 0f -> "Safety limiter guarding ${formatSignedDb(config.preampDb)}"
                else -> "Idle · headroom clean"
            },
            healthy = config.bitPerfect || (!config.loudnessNorm && config.preampDb <= 0f),
        ),
    )

    LazyColumn(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Dac's stuff", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(StatusAmber.copy(alpha = 0.16f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text("BETA", color = StatusAmber, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
                }
            }
        }
        item {
            BentoCard(
                title = "Bit-Perfect Passthrough",
                enabled = config.bitPerfect,
                onToggle = { onConfigChange(config.copy(bitPerfect = it)) },
            ) {
                Text(
                    text = "Bypasses EQ, spatial FX, and limiter for pure output",
                    color = AudioLabPalette.PillInactiveFg,
                    fontSize = 12.sp,
                )
            }
        }
        // Mochy-style Signal Integrity XX/100 scorecard
        item {
            Surface(
                shape = RoundedCornerShape(HubCardRadius),
                color = HubCardBg,
                border = BorderStroke(1.dp, HubCardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Signal integrity",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = if (telemetry != null) {
                                    "Live Rust telemetry · ${telemetry.bpm.toInt()} BPM · ${telemetry.vocalPct}% vocal"
                                } else {
                                    "Live Rust telemetry · waiting for stream"
                                },
                                color = MutedText,
                                fontSize = 11.sp,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "$score",
                                color = scoreColor,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Black,
                            )
                            Text(
                                text = "/100",
                                color = MutedText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(bottom = 3.dp),
                            )
                        }
                    }

                    // Progress meter bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFF26262B)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth((score / 100f).coerceIn(0f, 1f))
                                .clip(RoundedCornerShape(50))
                                .background(scoreColor),
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        checks.forEach { row ->
                            SignalIntegrityCheckRow(row)
                        }
                    }
                }
            }
        }
        // Monochrome FLAC servers card
        item {
            Surface(
                shape = RoundedCornerShape(HubCardRadius),
                color = HubCardBg,
                border = BorderStroke(1.dp, HubCardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "FLAC SERVERS (MONOCHROME)",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = serverInput,
                            onValueChange = onServerInputChange,
                            placeholder = { Text("https://monochrome-instance.example") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        PillButton(
                            label = "Add",
                            active = true,
                            onClick = onAddServer,
                        )
                    }
                    monochromeServers.forEach { url ->
                        val probe = probeResults[url]
                        val statusLabel = when (probe?.status) {
                            ServerProbeStatus.REACHABLE -> "OK · ${probe.latencyMs}ms"
                            ServerProbeStatus.AUTH_REQUIRED -> "AUTH"
                            ServerProbeStatus.RATE_LIMITED -> "429"
                            ServerProbeStatus.UNREACHABLE -> "DOWN"
                            null -> if (onProbeServer != null) "Probe" else ""
                        }
                        val statusColor = when (probe?.status) {
                            ServerProbeStatus.REACHABLE -> StatusGreen
                            ServerProbeStatus.AUTH_REQUIRED -> StatusAmber
                            ServerProbeStatus.RATE_LIMITED -> StatusOrange
                            ServerProbeStatus.UNREACHABLE -> StatusRed
                            null -> AudioLabPalette.PillInactiveFg
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(AudioLabPalette.Well)
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = url,
                                color = Color.White,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (statusLabel.isNotEmpty() && onProbeServer != null) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(statusColor.copy(alpha = 0.16f))
                                        .clickable { onProbeServer(url) }
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                ) {
                                    Text(
                                        text = statusLabel,
                                        color = statusColor,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                            PillButton(label = "Remove", active = false, onClick = { onRemoveServer(url) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SignalIntegrityCheckRow(row: SignalCheckRow) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF1D1D20))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = if (row.healthy) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
            contentDescription = null,
            tint = if (row.healthy) StatusGreen else StatusAmber,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = row.label,
            color = MutedText,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.width(62.dp),
        )
        Text(
            text = row.value,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

private fun activeFxLabels(config: AudioLabConfig): List<String> = buildList {
    if (config.widening3dEnabled) add("3D SIMS")
    if (config.eightDEnabled) add("8D AUDIO")
    if (config.reverbEnabled) add("REVERB")
    if (config.dolbyAtmosEnabled) add("DOLBY")
    if (config.crossfeedEnabled) add("CROSSFEED")
    if (config.loudnessContour) add("LOUDNESS")
    if (config.loudnessNorm) add("NORMALIZER")
    if (config.monoEnabled) add("MONO")
    if (abs(config.pitchSemitones) > 0.05f) add("PITCH")
    if (config.vocalMode != 0) add("VOCAL SEP")
}

private fun computeSignalIntegrityScore(
    config: AudioLabConfig,
    activeFxCount: Int,
    eqNonFlat: Boolean,
    hasServers: Boolean,
    hasReachableServer: Boolean,
): Int {
    if (config.bitPerfect) {
        val sourceBonus = when {
            hasReachableServer -> 10
            hasServers -> 4
            else -> -12
        }
        return (90 + sourceBonus).coerceIn(0, 100)
    }
    var score = 62
    score += when {
        hasReachableServer -> 18
        hasServers -> 6
        else -> -14
    }
    if (eqNonFlat) score -= 8
    score -= (activeFxCount * 6).coerceAtMost(30)
    if (config.loudnessNorm) score -= 6
    if (config.preampDb > 0f) score -= 4
    if (config.crossfadeMs > 0) score -= 3
    if (config.monoEnabled) score -= 5
    return score.coerceIn(10, 100)
}

private fun formatSignedDb(value: Float): String {
    val tenths = (value * 10f).roundToInt()
    val sign = if (tenths >= 0) "+" else "-"
    val absT = abs(tenths)
    return "$sign${absT / 10}.${absT % 10} dB"
}

private fun formatHz(value: Float): String {
    val hundredths = (value * 100f).roundToInt()
    val absH = abs(hundredths)
    val frac = (absH % 100).toString().padStart(2, '0')
    return "${absH / 100}.$frac Hz"
}

@Composable
private fun BentoCard(
    title: String,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    showToggle: Boolean = true,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(AudioLabPalette.CardRadius),
        color = HubCardBg,
        border = BorderStroke(AudioLabPalette.BorderWidth, HubCardBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                if (showToggle) WhitePillToggle(checked = enabled, onCheckedChange = onToggle)
            }
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
fun WhitePillToggle(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val trackColor by animateColorAsState(
        targetValue = if (checked) Color.White else AudioLabPalette.Well,
        animationSpec = tween(180),
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) Color.Black else Color(0xFF8E8E93),
        animationSpec = tween(180),
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 23.dp else 3.dp,
        animationSpec = tween(180),
    )
    Box(
        modifier = Modifier
            .width(48.dp)
            .height(28.dp)
            .clip(RoundedCornerShape(50))
            .background(trackColor)
            .clickable { onCheckedChange(!checked) },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(22.dp)
                .clip(CircleShape)
                .background(thumbColor),
        )
    }
}

@Composable
private fun PillButton(label: String, active: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (active) AudioLabPalette.PillActiveBg else AudioLabPalette.PillInactiveBg)
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            color = if (active) AudioLabPalette.PillActiveFg else AudioLabPalette.PillInactiveFg,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun whiteSliderColors() = SliderDefaults.colors(
    thumbColor = Color.White,
    activeTrackColor = Color.White,
    inactiveTrackColor = AudioLabPalette.Well,
)

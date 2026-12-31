package com.softify.feature.audiolab

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

// Mochy-exact borderless tonal dark palette
internal val LabDotBg = Color(0xFF0D0D0E)
internal val LabDotColor = Color(0xFF1E1E20)
internal val LabSheetBg = Color(0xFF000000)
internal val LabCardBg = Color(0xFF1C1C1E)
internal val LabWellBg = Color(0xFF0F0F11)
internal val LabInnerRoomBg = Color(0xFF0B0B0D)
internal val LabCardRadius = 26.dp
internal val LabSheetTopRadius = 28.dp
internal val LabWireframeStroke = Color(0xFF6E6E73)
internal val LabMutedText = Color(0xFF8E8E93)
internal val LabSecondaryText = Color(0xFFAEAEB2)
internal val LabTrackOff = Color(0xFF38383A)
internal val LabStatusGreen = Color(0xFF4ADE80)
internal val LabStatusAmber = Color(0xFFFACC15)
internal val LabStatusOrange = Color(0xFFFB923C)
internal val LabStatusRed = Color(0xFFFB7185)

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

    Box(modifier = Modifier.fillMaxSize()) {
        // Subtle dot-matrix background visible behind all Audio Lab & Audio FX top headers
        DotMatrixBackground(modifier = Modifier.fillMaxSize())

        AnimatedContent(
            targetState = page,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
            modifier = Modifier.fillMaxSize(),
        ) { current ->
            when (current) {
                LabPage.HUB -> LabHubPage(
                    config = config,
                    onSelect = { page = it },
                )

                LabPage.EQUALIZER -> LabSubPageScaffold(
                    title = "Equalizer",
                    onBack = { page = LabPage.HUB },
                    headerTrailing = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        onConfigChange(config.copy(eqBandsDb = List(10) { 0f }, preampDb = 0f))
                                    }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Reset EQ",
                                    tint = LabSecondaryText,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "Reset",
                                    color = LabSecondaryText,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                            WhitePillToggle(
                                checked = config.eqEnabled,
                                onCheckedChange = { onConfigChange(config.copy(eqEnabled = it)) },
                            )
                        }
                    },
                ) {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        item {
                            EqCurveAndSliders(
                                enabled = config.eqEnabled,
                                bandsDb = config.eqBandsDb,
                                onBandsChange = { updated -> onConfigChange(config.copy(eqBandsDb = updated)) },
                                onAuditionOriginalChange = onAuditionOriginalChange,
                                autoEqService = autoEqService,
                            )
                        }
                        item {
                            BentoCard(title = "Preamp", enabled = true, onToggle = {}, showToggle = false) {
                                CapsuleSliderRow(
                                    label = "Gain",
                                    valueText = formatSignedDb(config.preampDb),
                                    value = config.preampDb,
                                    valueRange = -12f..12f,
                                    onValueChange = { onConfigChange(config.copy(preampDb = it)) },
                                )
                            }
                        }
                    }
                }

                LabPage.FX -> AudioFxPage(
                    config = config,
                    onBack = { page = LabPage.HUB },
                    onConfigChange = onConfigChange,
                )

                LabPage.TRANSITION -> LabSubPageScaffold(
                    title = "Transition",
                    onBack = { page = LabPage.HUB },
                    headerTrailing = {
                        val isCross = config.crossfadeMs > 0
                        StatusChip(
                            label = if (isCross) "CROSSMIX" else "GAPLESS",
                            active = isCross,
                        )
                    },
                ) {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        item {
                            SectionEyebrow("MUSIC TRANSITIONS")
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
                                Text(
                                    text = "Seamless album flow without crossfade",
                                    color = LabMutedText,
                                    fontSize = 13.sp,
                                )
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
                }

                LabPage.SIGNAL -> LabSubPageScaffold(
                    title = "Audio Pass",
                    onBack = { page = LabPage.HUB },
                    headerTrailing = {
                        StatusChip(
                            label = if (config.bitPerfect) "BIT-PERFECT" else "DSP ACTIVE",
                            active = config.bitPerfect,
                        )
                    },
                ) {
                    SignalPathView(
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
}

@Composable
private fun LabHubPage(
    config: AudioLabConfig,
    onSelect: (LabPage) -> Unit,
) {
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

    Column(modifier = Modifier.fillMaxSize()) {
        // Dot-matrix hero header matching audiolab_real.jpg
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .padding(top = 16.dp, bottom = 22.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BackCircleButton(onClick = {}, interactive = false)
                if (config.bitPerfect) {
                    StatusChip(label = "BIT-PERFECT", active = true)
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Audio\nLab",
                color = Color.White,
                fontSize = 40.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 42.sp,
                letterSpacing = (-1).sp,
            )
        }

        // Rounded pure-black sheet holding borderless #1C1C1E 126.dp wireframe cards
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(topStart = LabSheetTopRadius, topEnd = LabSheetTopRadius))
                .background(LabSheetBg),
        ) {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // 1. Equalizer
                item {
                    MochyHubCard(
                        title = "Equalizer",
                        statusText = eqStatusText,
                        active = config.eqEnabled,
                        titleAtBottom = true,
                        heightDp = 126,
                        onClick = { onSelect(LabPage.EQUALIZER) },
                        art = {
                            EqualizerWireframeArt(
                                active = config.eqEnabled,
                                modifier = Modifier
                                    .width(180.dp)
                                    .height(136.dp)
                                    .offset(x = 34.dp, y = 4.dp),
                            )
                        },
                    )
                }
                // 2. Audio Effect
                item {
                    MochyHubCard(
                        title = "Audio Effect",
                        statusText = fxSubtitle,
                        active = activeFx.isNotEmpty(),
                        titleAtBottom = true,
                        heightDp = 126,
                        onClick = { onSelect(LabPage.FX) },
                        art = {
                            OutlinedFxWireframeArt(
                                active = activeFx.isNotEmpty(),
                                modifier = Modifier
                                    .width(205.dp)
                                    .height(126.dp)
                                    .offset(x = 24.dp, y = 10.dp),
                            )
                        },
                    )
                }
                // 3. Transition
                item {
                    MochyHubCard(
                        title = "Transition",
                        statusText = transitionText,
                        active = config.crossfadeMs > 0,
                        titleAtBottom = false,
                        showStatusDot = false,
                        heightDp = 96,
                        onClick = { onSelect(LabPage.TRANSITION) },
                        art = {
                            WaveformXArt(
                                active = config.crossfadeMs > 0,
                                modifier = Modifier
                                    .width(88.dp)
                                    .height(64.dp)
                                    .offset(x = (-2).dp),
                            )
                        },
                    )
                }
                // 4. Audio Pass
                item {
                    MochyHubCard(
                        title = "Audio Pass",
                        statusText = audioPassText,
                        active = config.bitPerfect,
                        titleAtBottom = false,
                        showStatusDot = config.bitPerfect,
                        heightDp = 106,
                        onClick = { onSelect(LabPage.SIGNAL) },
                        art = {
                            UsbCWireframeArt(
                                active = config.bitPerfect,
                                modifier = Modifier
                                    .width(132.dp)
                                    .height(92.dp)
                                    .offset(x = 18.dp, y = 26.dp),
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun AudioFxPage(
    config: AudioLabConfig,
    onBack: () -> Unit,
    onConfigChange: (AudioLabConfig) -> Unit,
) {
    val activeList = activeFxLabels(config)

    Column(modifier = Modifier.fillMaxSize()) {
        // Dot-matrix Audio FX header matching audio_fx.jpg
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .padding(horizontal = 22.dp)
                .padding(top = 16.dp),
        ) {
            Column(modifier = Modifier.align(Alignment.TopStart)) {
                BackCircleButton(onClick = onBack)
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Audio",
                    color = LabMutedText,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 28.sp,
                )
                Text(
                    text = "FX",
                    color = Color.White,
                    fontSize = 52.sp,
                    fontWeight = FontWeight.Black,
                    lineHeight = 52.sp,
                    letterSpacing = (-1.5).sp,
                )
            }

            // Right tilted stacked card deck wireframe (REVERB / 2 of 6 / NORMALIZER)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 4.dp, y = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val extraCount = (activeList.size - 2).coerceAtLeast(1)
                Text(
                    text = if (activeList.size > 2) "and $extraCount other" else "${activeList.size} active",
                    color = LabMutedText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(bottom = 10.dp),
                )
                FxCardDeckWireframe(
                    reverbOn = config.reverbEnabled,
                    activeCount = activeList.size.coerceAtLeast(2),
                )
            }
        }

        // Rounded pure-black sheet
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(topStart = LabSheetTopRadius, topEnd = LabSheetTopRadius))
                .background(LabSheetBg),
        ) {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Presets row
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Presets",
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF262629))
                                    .clickable {
                                        onConfigChange(
                                            config.copy(
                                                widening3dEnabled = true,
                                                reverbEnabled = true,
                                                eightDEnabled = false,
                                                spatialWidthPct = 70,
                                                reverbMixPct = 35,
                                            ),
                                        )
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("+", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Light)
                            }
                            PillButton(
                                label = "Studio",
                                active = config.widening3dEnabled && !config.reverbEnabled && !config.eightDEnabled,
                                onClick = {
                                    onConfigChange(
                                        config.copy(
                                            widening3dEnabled = true,
                                            spatialWidthPct = 60,
                                            reverbEnabled = false,
                                            eightDEnabled = false,
                                        ),
                                    )
                                },
                            )
                            PillButton(
                                label = "Hall",
                                active = config.reverbEnabled && config.reverbPreset == ReverbPreset.HALL,
                                onClick = {
                                    onConfigChange(
                                        config.copy(
                                            reverbEnabled = true,
                                            reverbPreset = ReverbPreset.HALL,
                                            reverbMixPct = ReverbPreset.HALL.mixPct,
                                        ),
                                    )
                                },
                            )
                            PillButton(
                                label = "8D Space",
                                active = config.eightDEnabled,
                                onClick = {
                                    onConfigChange(
                                        config.copy(
                                            eightDEnabled = true,
                                            widening3dEnabled = true,
                                        ),
                                    )
                                },
                            )
                            PillButton(
                                label = "Clean",
                                active = activeList.isEmpty(),
                                onClick = {
                                    onConfigChange(
                                        config.copy(
                                            widening3dEnabled = false,
                                            reverbEnabled = false,
                                            eightDEnabled = false,
                                            dolbyAtmosEnabled = false,
                                            crossfeedEnabled = false,
                                            loudnessContour = false,
                                            loudnessNorm = false,
                                            monoEnabled = false,
                                            pitchSemitones = 0f,
                                            vocalMode = 0,
                                        ),
                                    )
                                },
                            )
                        }
                    }
                }

                // 3D Sims card matching audio_fx.jpg
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(LabCardRadius))
                            .background(LabCardBg)
                            .padding(16.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            ThreeDSimsCubeCanvas(
                                enabled = config.widening3dEnabled,
                                widthPct = config.spatialWidthPct,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(148.dp),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "3D Sims",
                                    color = Color.White,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                WhitePillToggle(
                                    checked = config.widening3dEnabled,
                                    onCheckedChange = { onConfigChange(config.copy(widening3dEnabled = it)) },
                                )
                            }
                            CapsuleSliderRow(
                                label = "Stage width",
                                valueText = "${config.spatialWidthPct}%",
                                value = config.spatialWidthPct.toFloat(),
                                valueRange = 0f..100f,
                                enabled = config.widening3dEnabled,
                                onValueChange = { onConfigChange(config.copy(spatialWidthPct = it.toInt())) },
                            )
                        }
                    }
                }

                // Reverb card matching eight_d_real.jpg capsule sliders layout
                item {
                    BentoCard(
                        title = "Reverb",
                        enabled = config.reverbEnabled,
                        onToggle = { onConfigChange(config.copy(reverbEnabled = it)) },
                    ) {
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
                        Spacer(Modifier.height(16.dp))
                        CapsuleSliderRow(
                            label = "Mix",
                            valueText = "${config.reverbMixPct}%",
                            value = config.reverbMixPct.toFloat(),
                            valueRange = 0f..100f,
                            enabled = config.reverbEnabled,
                            onValueChange = { onConfigChange(config.copy(reverbMixPct = it.toInt())) },
                        )
                        Spacer(Modifier.height(12.dp))
                        CapsuleSliderRow(
                            label = "Room size",
                            valueText = "${config.reverbPreset.roomPct}%",
                            value = config.reverbPreset.roomPct.toFloat(),
                            valueRange = 0f..100f,
                            enabled = false,
                            onValueChange = {},
                        )
                        Spacer(Modifier.height(12.dp))
                        CapsuleSliderRow(
                            label = "Damping",
                            valueText = "${config.reverbPreset.dampPct}%",
                            value = config.reverbPreset.dampPct.toFloat(),
                            valueRange = 0f..100f,
                            enabled = false,
                            onValueChange = {},
                        )
                        Spacer(Modifier.height(14.dp))
                        SectionEyebrow("FINE TUNE")
                        Spacer(Modifier.height(10.dp))
                        CapsuleSliderRow(
                            label = "Dry",
                            valueText = "${(100 - config.reverbMixPct / 2).coerceIn(0, 100)}%",
                            value = (100 - config.reverbMixPct / 2).coerceIn(0, 100).toFloat(),
                            valueRange = 0f..100f,
                            enabled = false,
                            onValueChange = {},
                        )
                        Spacer(Modifier.height(12.dp))
                        CapsuleSliderRow(
                            label = "Width",
                            valueText = "${config.spatialWidthPct}%",
                            value = config.spatialWidthPct.toFloat(),
                            valueRange = 0f..100f,
                            enabled = config.reverbEnabled,
                            onValueChange = { onConfigChange(config.copy(spatialWidthPct = it.toInt())) },
                        )
                    }
                }

                // 8D Audio card matching eight_d_real.jpg bottom card
                item {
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
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                    Text(
                                        text = "8D Audio",
                                        color = Color.White,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "Rotating spatial sound that moves around you",
                                        color = LabMutedText,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Reset 8D speed",
                                        tint = LabMutedText,
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                onConfigChange(config.copy(eightDSpeedHz = EightDPreset.BALANCED.speedHz))
                                            },
                                    )
                                    WhitePillToggle(
                                        checked = config.eightDEnabled,
                                        onCheckedChange = { onConfigChange(config.copy(eightDEnabled = it)) },
                                    )
                                }
                            }
                            EightDOrbitCanvas(enabled = config.eightDEnabled, speedHz = config.eightDSpeedHz)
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
                            CapsuleSliderRow(
                                label = "Rotation speed",
                                valueText = formatHz(config.eightDSpeedHz),
                                value = config.eightDSpeedHz,
                                valueRange = 0.05f..0.5f,
                                enabled = config.eightDEnabled,
                                onValueChange = { onConfigChange(config.copy(eightDSpeedHz = it)) },
                            )
                        }
                    }
                }

                item { DolbyAndExtrasCards(config = config, onConfigChange = onConfigChange) }

                item {
                    BentoCard(
                        title = "Mono Audio",
                        enabled = config.monoEnabled,
                        onToggle = { onConfigChange(config.copy(monoEnabled = it)) },
                    ) {
                        Text(
                            text = "Combines left and right channels into one signal",
                            color = LabMutedText,
                            fontSize = 13.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LabSubPageScaffold(
    title: String,
    onBack: () -> Unit,
    headerTrailing: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BackCircleButton(onClick = onBack)
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                )
            }
            headerTrailing()
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(topStart = LabSheetTopRadius, topEnd = LabSheetTopRadius))
                .background(LabSheetBg),
        ) {
            content()
        }
    }
}

@Composable
private fun FxCardDeckWireframe(
    reverbOn: Boolean,
    activeCount: Int,
) {
    val cardBorderColor = Color(0xFF3A3A3D)
    val cardFill = Color(0xFF1A1A1C)
    Box(
        modifier = Modifier
            .width(154.dp)
            .height(126.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        // Back tilted cards
        for ((angle, dx, alpha) in listOf(
            Triple(10f, 18.dp, 0.45f),
            Triple(5f, 11.dp, 0.65f),
            Triple(1f, 5.dp, 0.85f),
        )) {
            Box(
                modifier = Modifier
                    .offset(x = dx, y = (-6).dp)
                    .width(114.dp)
                    .height(112.dp)
                    .rotate(angle)
                    .clip(RoundedCornerShape(18.dp))
                    .background(cardFill.copy(alpha = alpha))
                    .padding(1.dp)
                    .background(Color(0xFF18181A).copy(alpha = alpha)),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRoundRect(
                        color = cardBorderColor.copy(alpha = alpha),
                        cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx()),
                        style = Stroke(width = 1.2.dp.toPx()),
                    )
                }
                if (angle == 5f) {
                    Text(
                        text = "NORMALIZER",
                        color = Color(0xFF7A7A80),
                        fontSize = 8.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .rotate(90f)
                            .offset(y = (-34).dp),
                    )
                }
            }
        }
        // Front REVERB card
        Box(
            modifier = Modifier
                .offset(x = (-10).dp, y = 2.dp)
                .width(118.dp)
                .height(112.dp)
                .rotate(-5f)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF1B1B1D)),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRoundRect(
                    color = Color(0xFF424246),
                    cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx()),
                    style = Stroke(width = 1.2.dp.toPx()),
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (reverbOn) "ON" else "OFF",
                        color = Color(0xFF6E6E73),
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "$activeCount of 6",
                        color = Color(0xFF6E6E73),
                        fontSize = 8.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Text(
                    text = "REVERB",
                    color = Color(0xFF7C7C82),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                )
            }
        }
    }
}

@Composable
private fun MochyHubCard(
    title: String,
    statusText: String,
    active: Boolean,
    titleAtBottom: Boolean,
    showStatusDot: Boolean = true,
    heightDp: Int,
    onClick: () -> Unit,
    art: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .clip(RoundedCornerShape(LabCardRadius))
            .background(LabCardBg)
            .clickable(onClick = onClick),
    ) {
        // Right-edge clipped wireframe art
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight(),
            contentAlignment = Alignment.CenterEnd,
        ) {
            art()
        }

        // Left text stack
        if (titleAtBottom) {
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .fillMaxWidth(0.72f)
                    .padding(horizontal = 22.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    if (showStatusDot) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (active) LabStatusGreen else Color(0xFF5A5A60)),
                        )
                    }
                    Text(
                        text = statusText,
                        color = if (active) LabSecondaryText else LabMutedText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.4.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .fillMaxWidth(0.72f)
                    .padding(horizontal = 22.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp,
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (showStatusDot) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (active) LabStatusGreen else Color(0xFF5A5A60)),
                        )
                    }
                    Text(
                        text = statusText,
                        color = if (active && showStatusDot) LabStatusGreen else LabMutedText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun EqualizerWireframeArt(active: Boolean, modifier: Modifier = Modifier) {
    val strokeColor = if (active) LabWireframeStroke else Color(0xFF48484C)
    Canvas(modifier = modifier) {
        val sw = 2.6.dp.toPx()
        val rectW = size.width * 0.88f
        val rectH = size.height * 1.18f
        val left = (size.width - rectW) / 2f
        val top = (size.height - rectH) / 2f + 16.dp.toPx()
        val r = 28.dp.toPx()

        rotate(degrees = -16f, pivot = Offset(size.width * 0.52f, size.height * 0.58f)) {
            drawRoundRect(
                color = strokeColor,
                topLeft = Offset(left, top),
                size = Size(rectW, rectH),
                cornerRadius = CornerRadius(r, r),
                style = Stroke(width = sw),
            )
            val xs = listOf(left + rectW * 0.25f, left + rectW * 0.50f, left + rectW * 0.75f)
            val knobs = listOf(0.54f, 0.50f, 0.46f)
            val knobR = 11.dp.toPx()
            for (i in xs.indices) {
                val x = xs[i]
                drawLine(
                    color = strokeColor,
                    start = Offset(x, top + 20.dp.toPx()),
                    end = Offset(x, top + rectH - 18.dp.toPx()),
                    strokeWidth = sw,
                    cap = StrokeCap.Round,
                )
                val cy = top + rectH * knobs[i]
                drawCircle(color = LabCardBg, radius = knobR, center = Offset(x, cy))
                drawCircle(color = strokeColor, radius = knobR, center = Offset(x, cy), style = Stroke(width = sw))
            }
        }
    }
}

@Composable
private fun OutlinedFxWireframeArt(active: Boolean, modifier: Modifier = Modifier) {
    val strokeColor = if (active) LabWireframeStroke else Color(0xFF48484C)
    Canvas(modifier = modifier) {
        val sw = 1.9.dp.toPx()
        val h = size.height * 0.92f
        val topY = size.height * 0.04f
        val slant = h * 0.22f
        val t = h * 0.072f // stroke thickness of hollow letters

        // Hollow italic 'F'
        val fx = size.width * 0.06f
        val fW = h * 0.52f
        val fMidY = topY + h * 0.44f
        val fPath = Path().apply {
            // Top-left corner going clockwise
            moveTo(fx + slant, topY)
            lineTo(fx + slant + fW, topY)
            lineTo(fx + slant + fW - t * 0.22f, topY + t)
            lineTo(fx + slant + t * 0.85f, topY + t)
            // Down inside to crossbar top
            val midSlant = slant * (1f - (fMidY - topY) / h)
            lineTo(fx + midSlant + t * 0.85f, fMidY)
            lineTo(fx + midSlant + fW * 0.82f, fMidY)
            lineTo(fx + midSlant + fW * 0.82f - t * 0.22f, fMidY + t)
            lineTo(fx + midSlant + t * 0.65f, fMidY + t)
            // Down to bottom
            lineTo(fx + t, topY + h)
            lineTo(fx, topY + h)
            close()
        }
        drawPath(fPath, color = strokeColor, style = Stroke(width = sw, join = StrokeJoin.Miter))

        // Hollow italic 'X'
        val xx = fx + fW + h * 0.08f
        val xW = h * 0.62f
        val xBot = topY + h
        val strokeArm1 = Path().apply {
            moveTo(xx + slant, topY)
            lineTo(xx + slant + t * 1.15f, topY)
            lineTo(xx + xW, xBot)
            lineTo(xx + xW - t * 1.15f, xBot)
            close()
        }
        val strokeArm2 = Path().apply {
            moveTo(xx + slant + xW - t * 1.15f, topY)
            lineTo(xx + slant + xW, topY)
            lineTo(xx + t * 1.15f, xBot)
            lineTo(xx, xBot)
            close()
        }
        drawPath(strokeArm1, color = strokeColor, style = Stroke(width = sw, join = StrokeJoin.Miter))
        drawPath(strokeArm2, color = strokeColor, style = Stroke(width = sw, join = StrokeJoin.Miter))
    }
}

@Composable
private fun WaveformXArt(active: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val colorA = if (active) Color(0xFF98989D) else LabWireframeStroke
        val colorB = if (active) Color(0xFF6E6E73) else Color(0xFF56565A)
        val pathA = Path().apply {
            moveTo(w * 0.08f, h * 0.14f)
            cubicTo(w * 0.44f, h * 0.14f, w * 0.56f, h * 0.86f, w * 0.92f, h * 0.86f)
        }
        val pathB = Path().apply {
            moveTo(w * 0.08f, h * 0.86f)
            cubicTo(w * 0.44f, h * 0.86f, w * 0.56f, h * 0.14f, w * 0.92f, h * 0.14f)
        }
        val sw = 2.4.dp.toPx()
        drawPath(pathA, color = colorA, style = Stroke(width = sw, cap = StrokeCap.Round))
        drawPath(pathB, color = colorB, style = Stroke(width = sw, cap = StrokeCap.Round))
    }
}

@Composable
private fun UsbCWireframeArt(active: Boolean, modifier: Modifier = Modifier) {
    val strokeColor = if (active) LabStatusGreen.copy(alpha = 0.65f) else Color(0xFF5C5C60)
    Canvas(modifier = modifier) {
        val sw = 2.0.dp.toPx()
        // Outer rounded USB-C plug shell
        val shellW = size.width * 0.44f
        val shellH = size.height * 0.58f
        val shellX = size.width * 0.24f
        val shellY = size.height * 0.26f
        drawRoundRect(
            color = strokeColor,
            topLeft = Offset(shellX, shellY),
            size = Size(shellW, shellH),
            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
            style = Stroke(width = sw),
        )
        // Left metal tip
        val tipW = size.width * 0.14f
        val tipH = shellH * 0.54f
        drawRoundRect(
            color = strokeColor,
            topLeft = Offset(shellX - tipW + 2f, shellY + (shellH - tipH) / 2f),
            size = Size(tipW, tipH),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
            style = Stroke(width = sw),
        )
        // Cable trailing right
        drawLine(
            color = strokeColor,
            start = Offset(shellX + shellW, shellY + shellH * 0.5f),
            end = Offset(size.width, shellY + shellH * 0.5f),
            strokeWidth = sw,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
internal fun DotMatrixBackground(modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier.background(LabDotBg),
    ) {
        val step = 14.dp.toPx()
        val radius = 0.75.dp.toPx()
        var y = step / 2f
        while (y < size.height) {
            var x = step / 2f
            while (x < size.width) {
                drawCircle(color = LabDotColor, radius = radius, center = Offset(x, y))
                x += step
            }
            y += step
        }
    }
}

@Composable
private fun BackCircleButton(
    onClick: () -> Unit,
    interactive: Boolean = true,
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(Color(0xFF48484A))
            .then(if (interactive) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(14.dp)) {
            val path = Path().apply {
                moveTo(size.width * 0.66f, size.height * 0.18f)
                lineTo(size.width * 0.30f, size.height * 0.50f)
                lineTo(size.width * 0.66f, size.height * 0.82f)
            }
            drawPath(
                path = path,
                color = Color.White,
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}

@Composable
private fun StatusChip(label: String, active: Boolean) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (active) LabStatusGreen.copy(alpha = 0.14f) else Color(0xFF262629))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(if (active) LabStatusGreen else LabMutedText),
        )
        Text(
            text = label,
            color = if (active) LabStatusGreen else LabSecondaryText,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
        )
    }
}

@Composable
internal fun SectionEyebrow(text: String) {
    Text(
        text = text,
        color = LabMutedText,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.4.sp,
        modifier = Modifier.padding(start = 2.dp),
    )
}

/**
 * Pure 6.dp tall rounded capsule slider bar matching eight_d_real.jpg —
 * #FFFFFF filled track + #38383A unfilled track, NO circular thumb, silky drag & tap.
 */
@Composable
internal fun CapsuleSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    activeColor: Color = Color.White,
    inactiveColor: Color = LabTrackOff,
) {
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentRange by rememberUpdatedState(valueRange)
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(1e-6f)
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(22.dp)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val w = size.width.coerceAtLeast(1).toFloat()
                    fun emit(px: Float) {
                        val f = (px / w).coerceIn(0f, 1f)
                        val r = currentRange
                        currentOnValueChange(r.start + f * (r.endInclusive - r.start))
                    }
                    emit(down.position.x)
                    drag(down.id) { change ->
                        change.consume()
                        emit(change.position.x)
                    }
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp),
        ) {
            val r = CornerRadius(size.height / 2f, size.height / 2f)
            drawRoundRect(
                color = if (enabled) inactiveColor else inactiveColor.copy(alpha = 0.55f),
                cornerRadius = r,
            )
            if (fraction > 0f) {
                drawRoundRect(
                    color = if (enabled) activeColor else activeColor.copy(alpha = 0.42f),
                    size = Size((size.width * fraction).coerceAtLeast(size.height), size.height),
                    cornerRadius = r,
                )
            }
        }
    }
}

@Composable
internal fun CapsuleSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    enabled: Boolean = true,
    activeColor: Color = Color.White,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                color = if (enabled) Color.White else LabMutedText,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = valueText,
                color = if (enabled) Color.White else LabMutedText,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        CapsuleSlider(
            value = value,
            valueRange = valueRange,
            enabled = enabled,
            activeColor = activeColor,
            onValueChange = onValueChange,
        )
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
    val bgColor = if (selected) Color(0xFF28282B) else LabCardBg
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LabCardRadius))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 18.dp),
    ) {
        if (isCrossMix) {
            WaveformXArt(
                active = selected,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(84.dp)
                    .height(48.dp)
                    .alpha(if (selected) 0.9f else 0.55f),
            )
        }
        Column(
            modifier = Modifier.fillMaxWidth(0.74f),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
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
            Text(subtitle, color = LabMutedText, fontSize = 12.sp)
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

    val score = computeSignalIntegrityScore(
        config = config,
        activeFxCount = activeFx.size,
        eqNonFlat = eqActiveAndNonFlat,
        hasServers = monochromeServers.isNotEmpty(),
        hasReachableServer = reachableCount > 0,
    )
    val scoreColor = when {
        score >= 80 -> LabStatusGreen
        score >= 50 -> LabStatusAmber
        else -> LabStatusOrange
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

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("DAC & Signal Path", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(LabStatusAmber.copy(alpha = 0.16f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = "BETA",
                        color = LabStatusAmber,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                    )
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
                    color = LabMutedText,
                    fontSize = 13.sp,
                )
            }
        }
        // Borderless Signal Integrity scorecard
        item {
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
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Signal integrity",
                                color = Color.White,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = if (telemetry != null) {
                                    "Live Rust telemetry · ${telemetry.bpm.toInt()} BPM · ${telemetry.vocalPct}% vocal"
                                } else {
                                    "Live Rust telemetry · waiting for stream"
                                },
                                color = LabMutedText,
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
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Black,
                            )
                            Text(
                                text = "/100",
                                color = LabMutedText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(bottom = 4.dp),
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(LabTrackOff),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth((score / 100f).coerceIn(0f, 1f))
                                .clip(RoundedCornerShape(50))
                                .background(scoreColor),
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        checks.forEach { row ->
                            SignalIntegrityCheckRow(row)
                        }
                    }
                }
            }
        }
        // Monochrome FLAC servers card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(LabCardRadius))
                    .background(LabCardBg)
                    .padding(18.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionEyebrow("FLAC SERVERS (MONOCHROME)")
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = serverInput,
                            onValueChange = onServerInputChange,
                            placeholder = { Text("https://monochrome-instance.example", color = LabMutedText, fontSize = 12.sp) },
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
                            ServerProbeStatus.REACHABLE -> LabStatusGreen
                            ServerProbeStatus.AUTH_REQUIRED -> LabStatusAmber
                            ServerProbeStatus.RATE_LIMITED -> LabStatusOrange
                            ServerProbeStatus.UNREACHABLE -> LabStatusRed
                            null -> LabSecondaryText
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(LabWellBg)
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
            .clip(RoundedCornerShape(14.dp))
            .background(LabWellBg)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = if (row.healthy) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
            contentDescription = null,
            tint = if (row.healthy) LabStatusGreen else LabStatusAmber,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = row.label,
            color = LabMutedText,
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
    if (config.reverbEnabled) add("REVERB")
    if (config.eightDEnabled) add("8D AUDIO")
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

internal fun formatSignedDb(value: Float): String {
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
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
                if (showToggle) WhitePillToggle(checked = enabled, onCheckedChange = onToggle)
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

/**
 * Exact Mochy switch: 56×32.dp pill, #636366 track when ON + large 26.dp pure white circle thumb on right;
 * #2C2C2E track when OFF + #8E8E93 thumb on left.
 */
@Composable
fun WhitePillToggle(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val trackColor by animateColorAsState(
        targetValue = if (checked) Color(0xFF636366) else Color(0xFF2C2C2E),
        animationSpec = tween(180),
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) Color.White else Color(0xFF8E8E93),
        animationSpec = tween(180),
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 27.dp else 3.dp,
        animationSpec = tween(180),
    )
    Box(
        modifier = Modifier
            .width(56.dp)
            .height(32.dp)
            .clip(RoundedCornerShape(50))
            .background(trackColor)
            .clickable { onCheckedChange(!checked) },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(26.dp)
                .clip(CircleShape)
                .background(thumbColor),
        )
    }
}

@Composable
internal fun PillButton(label: String, active: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (active) Color.White else Color(0xFF262629))
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 9.dp),
    ) {
        Text(
            text = label,
            color = if (active) Color.Black else Color(0xFFD1D1D6),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

package com.softify.feature.audiolab

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.ui.semantics.Role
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

// Pure OLED Mochy-matched palette tokens
internal val LabDotBg = Color(0xFF000000)
internal val LabDotColor = Color(0xFF151518)
internal val LabSheetBg = Color(0xFF070709)
internal val LabCardBg = Color(0xFF141417)
internal val LabCardBorder = Color(0xFF202028)
internal val LabWellBg = Color(0xFF0B0B0D)
internal val LabInnerRoomBg = Color(0xFF0B0B0D)
internal val LabElevatedBg = Color(0xFF1C1C22)
internal val LabPillBg = Color(0xFF212127)
internal val LabCardRadius = 24.dp
internal val LabSheetTopRadius = 28.dp
internal val LabWireframeStroke = Color(0xFF6B6B78)
internal val LabTextPrimary = Color(0xFFF5F5F7)
internal val LabSecondaryText = Color(0xFF9A9AA3)
internal val LabMutedText = Color(0xFF82828E)
internal val LabTrackOff = Color(0xFF282830)
internal val LabStatusGreen = Color(0xFF4ADE80)
internal val LabStatusAmber = Color(0xFFFBBF24)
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

    Box(modifier = Modifier.fillMaxSize().background(LabDotBg)) {
        DotMatrixBackground(modifier = Modifier.fillMaxSize())

        AnimatedContent(
            targetState = page,
            transitionSpec = {
                (fadeIn(tween(190)) + slideInVertically(tween(190)) { it / 28 }) togetherWith fadeOut(tween(130))
            },
            modifier = Modifier.fillMaxSize(),
        ) { current ->
            when (current) {
                LabPage.HUB -> LabHubPage(
                    config = config,
                    monochromeServers = monochromeServers,
                    onSelect = { page = it },
                    onTurnOffVocalMode = {
                        onConfigChange(
                            config.copy(
                                vocalMode = 0,
                                vocalLevelPct = 100,
                                instrumentalLevelPct = 100,
                            ),
                        )
                    },
                )

                LabPage.EQUALIZER -> LabSubPageScaffold(
                    title = "Equalizer",
                    subtitle = "10-band parametric shaping & AutoEq profiles",
                    onBack = { page = LabPage.HUB },
                    headerTrailing = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(LabPillBg)
                                    .clickable {
                                        onConfigChange(config.copy(eqBandsDb = List(10) { 0f }, preampDb = 0f))
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Reset EQ",
                                    tint = LabSecondaryText,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "Reset",
                                    color = LabTextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            WhitePillToggle(
                                checked = config.eqEnabled,
                                onCheckedChange = { onConfigChange(config.copy(eqEnabled = it)) },
                            )
                        }
                    },
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        LazyColumn(
                            modifier = Modifier.widthIn(max = 1040.dp).fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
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
                                BentoCard(
                                    title = "Preamp",
                                    subtitle = "Headroom compensation before EQ boost",
                                    enabled = true,
                                    onToggle = {},
                                    showToggle = false,
                                ) {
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
                }

                LabPage.FX -> AudioFxPage(
                    config = config,
                    onBack = { page = LabPage.HUB },
                    onConfigChange = onConfigChange,
                )

                LabPage.TRANSITION -> LabSubPageScaffold(
                    title = "Transition",
                    subtitle = "Gapless flow & equal-power CrossMix curves",
                    onBack = { page = LabPage.HUB },
                    headerTrailing = {
                        val isCross = config.crossfadeMs > 0
                        StatusChip(
                            label = if (isCross) "CROSSMIX ${config.crossfadeMs / 1000}S" else "GAPLESS",
                            active = isCross,
                        )
                    },
                ) {
                    BoxWithConstraints(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        val twoCol = maxWidth >= 680.dp
                        val modes = listOf(
                            0 to "Gapless",
                            3000 to "Short (3s)",
                            6000 to "CrossMix (6s)",
                            10000 to "Long (10s)",
                        )
                        LazyColumn(
                            modifier = Modifier.widthIn(max = 1040.dp).fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            item {
                                SectionEyebrow("MUSIC TRANSITIONS")
                            }
                            item {
                                BentoCard(
                                    title = "Gapless playback",
                                    subtitle = "Seamless album flow preserving exact track boundaries",
                                    enabled = config.gapless && config.crossfadeMs == 0,
                                    onToggle = { enableGapless ->
                                        onConfigChange(
                                            config.copy(
                                                gapless = true,
                                                crossfadeMs = if (enableGapless) 0 else 6000,
                                            ),
                                        )
                                    },
                                ) {}
                            }
                            if (twoCol) {
                                items(2, key = { "transition_row_$it" }) { rowIdx ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    ) {
                                        for (col in 0..1) {
                                            val (ms, label) = modes[rowIdx * 2 + col]
                                            TransitionOptionCard(
                                                title = label,
                                                subtitle = if (ms == 0) {
                                                    "Zero overlap · preserve track boundaries"
                                                } else {
                                                    "Equal-power vocal-overlap S-curve with bass cut"
                                                },
                                                selected = config.crossfadeMs == ms,
                                                isCrossMix = ms > 0,
                                                onClick = { onConfigChange(config.copy(crossfadeMs = ms, gapless = true)) },
                                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                            )
                                        }
                                    }
                                }
                            } else {
                                item {
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        modes.forEach { (ms, label) ->
                                            TransitionOptionCard(
                                                title = label,
                                                subtitle = if (ms == 0) {
                                                    "Zero overlap · preserve track boundaries"
                                                } else {
                                                    "Equal-power vocal-overlap S-curve with bass cut"
                                                },
                                                selected = config.crossfadeMs == ms,
                                                isCrossMix = ms > 0,
                                                onClick = { onConfigChange(config.copy(crossfadeMs = ms, gapless = true)) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                LabPage.SIGNAL -> LabSubPageScaffold(
                    title = "Audio Pass",
                    subtitle = "Bit-perfect routing, telemetry & Monochrome FLAC sources",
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
                            val cleanUrl = serverInput.trim()
                            val valid = runCatching {
                                val u = java.net.URI(cleanUrl)
                                (u.scheme == "https" || u.scheme == "http") && !u.host.isNullOrBlank()
                            }.getOrDefault(false)
                            if (valid) {
                                onAddServer(cleanUrl)
                                serverInput = ""
                            }
                        },
                        onRemoveServer = onRemoveServer,
                        onProbeServer = onProbeServer?.let { prober ->
                            { url ->
                                scope.launch {
                                    val res = runCatching { prober(url) }.getOrNull()
                                    if (res != null) {
                                        probeResults = probeResults + (url to res)
                                    }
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
    monochromeServers: List<String>,
    onSelect: (LabPage) -> Unit,
    onTurnOffVocalMode: () -> Unit,
) {
    val activeFx = activeFxLabels(config)
    val eqPresetMatch = EQ_PRESETS.firstOrNull { (_, presetBands) ->
        presetBands.indices.all { i -> abs(presetBands[i] - config.eqBandsDb.getOrElse(i) { 0f }) < 0.05f }
    }?.first
    val eqStatusText = when {
        !config.eqEnabled -> "BYPASSED"
        eqPresetMatch != null -> eqPresetMatch.uppercase()
        else -> "CUSTOM CURVE"
    }

    val fxSubtitle = when {
        activeFx.isEmpty() -> "ALL BYPASSED"
        activeFx.size <= 2 -> activeFx.joinToString(" · ")
        else -> "${activeFx[0]} · ${activeFx[1]} +${activeFx.size - 2}"
    }

    val transitionText = if (config.crossfadeMs > 0) {
        "CROSSMIX · ${config.crossfadeMs / 1000}S"
    } else {
        "GAPLESS"
    }

    val serverCount = monochromeServers.size
    val audioPassText = when {
        config.bitPerfect && serverCount > 0 -> "BIT-PERFECT · $serverCount FLAC"
        config.bitPerfect -> "BIT-PERFECT"
        serverCount > 0 -> "$serverCount FLAC ${if (serverCount == 1) "SERVER" else "SERVERS"}"
        else -> "DSP PIPELINE"
    }

    val activeModuleCount = buildList {
        if (config.eqEnabled) add("EQ")
        addAll(activeFx)
        if (config.crossfadeMs > 0) add("CROSSMIX")
        if (config.bitPerfect) add("BIT-PERFECT")
    }.size
    val dspLiveLabel = when {
        config.bitPerfect -> "BIT-PERFECT"
        activeModuleCount > 0 -> "$activeModuleCount ACTIVE"
        else -> "TRANSPARENT"
    }
    val dspLive = config.bitPerfect || activeModuleCount > 0

    Column(modifier = Modifier.fillMaxSize()) {
        // Refined studio header over dot-matrix top band
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                modifier = Modifier
                    .widthIn(max = 1040.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp)
                    .padding(top = 28.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(
                    modifier = Modifier.weight(1f).padding(end = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = "Audio Lab",
                        color = LabTextPrimary,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = 36.sp,
                        letterSpacing = (-0.8).sp,
                    )
                    Text(
                        text = "Precision DSP, spatial staging, and lossless signal routing",
                        color = LabSecondaryText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Normal,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                StatusChip(
                    label = dspLiveLabel,
                    active = dspLive,
                )
            }
        }

        // Rounded obsidian sheet with responsive 2x2 desktop bento hub grid
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(topStart = LabSheetTopRadius, topEnd = LabSheetTopRadius))
                .background(LabSheetBg),
            contentAlignment = Alignment.TopCenter,
        ) {
            val isWide = maxWidth >= 640.dp
            LazyColumn(
                modifier = Modifier.widthIn(max = 1040.dp).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 28.dp, vertical = 26.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (config.vocalMode == 1 || config.vocalMode == 2) {
                    item(key = "vocal_mode_warning") {
                        VocalModeWarningBanner(
                            vocalMode = config.vocalMode,
                            onTurnOff = onTurnOffVocalMode,
                        )
                    }
                }
                if (isWide) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            StudioHubCard(
                                title = "Equalizer",
                                subtitle = "10-band curve & AutoEq",
                                statusText = eqStatusText,
                                active = config.eqEnabled,
                                onClick = { onSelect(LabPage.EQUALIZER) },
                                modifier = Modifier.weight(1f),
                                art = { isHovered ->
                                    EqualizerWireframeArt(
                                        active = config.eqEnabled,
                                        cardBg = if (isHovered) LabElevatedBg else LabCardBg,
                                        modifier = Modifier
                                            .width(214.dp)
                                            .height(198.dp)
                                            .offset(x = 34.dp, y = 20.dp),
                                    )
                                },
                            )
                            StudioHubCard(
                                title = "Audio Effect",
                                subtitle = "3D Sims, Reverb, 8D & Dolby",
                                statusText = fxSubtitle,
                                active = activeFx.isNotEmpty(),
                                onClick = { onSelect(LabPage.FX) },
                                modifier = Modifier.weight(1f),
                                art = { _ ->
                                    OutlinedFxWireframeArt(
                                        active = activeFx.isNotEmpty(),
                                        modifier = Modifier
                                            .width(236.dp)
                                            .height(170.dp)
                                            .offset(x = 26.dp, y = 18.dp),
                                    )
                                },
                            )
                        }
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            StudioHubCard(
                                title = "Transition",
                                subtitle = "Gapless & CrossMix curves",
                                statusText = transitionText,
                                active = config.crossfadeMs > 0,
                                showStatusDot = config.crossfadeMs > 0,
                                onClick = { onSelect(LabPage.TRANSITION) },
                                modifier = Modifier.weight(1f),
                                art = { _ ->
                                    WaveformXArt(
                                        active = config.crossfadeMs > 0,
                                        modifier = Modifier
                                            .width(164.dp)
                                            .height(110.dp)
                                            .offset(x = 10.dp, y = 4.dp),
                                    )
                                },
                            )
                            StudioHubCard(
                                title = "Audio Pass",
                                subtitle = "DAC path & Monochrome FLAC",
                                statusText = audioPassText,
                                active = config.bitPerfect || serverCount > 0,
                                showStatusDot = config.bitPerfect,
                                onClick = { onSelect(LabPage.SIGNAL) },
                                modifier = Modifier.weight(1f),
                                art = { _ ->
                                    UsbCWireframeArt(
                                        active = config.bitPerfect,
                                        modifier = Modifier
                                            .width(188.dp)
                                            .height(128.dp)
                                            .offset(x = 24.dp, y = 18.dp),
                                    )
                                },
                            )
                        }
                    }
                } else {
                    item {
                        StudioHubCard(
                            title = "Equalizer",
                            subtitle = "10-band curve & AutoEq",
                            statusText = eqStatusText,
                            active = config.eqEnabled,
                            onClick = { onSelect(LabPage.EQUALIZER) },
                            art = { isHovered ->
                                EqualizerWireframeArt(
                                    active = config.eqEnabled,
                                    cardBg = if (isHovered) LabElevatedBg else LabCardBg,
                                    modifier = Modifier
                                        .width(204.dp)
                                        .height(190.dp)
                                        .offset(x = 34.dp, y = 18.dp),
                                )
                            },
                        )
                    }
                    item {
                        StudioHubCard(
                            title = "Audio Effect",
                            subtitle = "3D Sims, Reverb, 8D & Dolby",
                            statusText = fxSubtitle,
                            active = activeFx.isNotEmpty(),
                            onClick = { onSelect(LabPage.FX) },
                            art = { _ ->
                                OutlinedFxWireframeArt(
                                    active = activeFx.isNotEmpty(),
                                    modifier = Modifier
                                        .width(226.dp)
                                        .height(162.dp)
                                        .offset(x = 28.dp, y = 16.dp),
                                )
                            },
                        )
                    }
                    item {
                        StudioHubCard(
                            title = "Transition",
                            subtitle = "Gapless & CrossMix curves",
                            statusText = transitionText,
                            active = config.crossfadeMs > 0,
                            showStatusDot = config.crossfadeMs > 0,
                            onClick = { onSelect(LabPage.TRANSITION) },
                            art = { _ ->
                                WaveformXArt(
                                    active = config.crossfadeMs > 0,
                                    modifier = Modifier
                                        .width(152.dp)
                                        .height(102.dp)
                                        .offset(x = 8.dp, y = 4.dp),
                                )
                            },
                        )
                    }
                    item {
                        StudioHubCard(
                            title = "Audio Pass",
                            subtitle = "DAC path & Monochrome FLAC",
                            statusText = audioPassText,
                            active = config.bitPerfect || serverCount > 0,
                            showStatusDot = config.bitPerfect,
                            onClick = { onSelect(LabPage.SIGNAL) },
                            art = { _ ->
                                UsbCWireframeArt(
                                    active = config.bitPerfect,
                                    modifier = Modifier
                                        .width(176.dp)
                                        .height(120.dp)
                                        .offset(x = 22.dp, y = 16.dp),
                                )
                            },
                        )
                    }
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

    val resetAllFx: () -> Unit = {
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
                vocalLevelPct = 100,
                instrumentalLevelPct = 100,
            ),
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Pure OLED dot-matrix Audio FX header matching audio_fx.jpg
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                modifier = Modifier
                    .widthIn(max = 1040.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(top = 20.dp, bottom = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        BackCircleButton(onClick = onBack)
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (activeList.isNotEmpty()) Color(0xFF282832) else LabPillBg)
                                .clickable(onClick = resetAllFx)
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Reset FX",
                                tint = if (activeList.isNotEmpty()) LabTextPrimary else LabSecondaryText,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "Reset FX",
                                color = if (activeList.isNotEmpty()) LabTextPrimary else LabSecondaryText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    // Two-tone stacked display title matching audio_fx.jpg
                    Column {
                        Text(
                            text = "Audio",
                            color = Color(0xFF7A7A86),
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 26.sp,
                            letterSpacing = (-0.6).sp,
                        )
                        Text(
                            text = "FX",
                            color = Color(0xFFFFFFFF),
                            fontSize = 48.sp,
                            fontWeight = FontWeight.Black,
                            lineHeight = 46.sp,
                            letterSpacing = (-1.4).sp,
                        )
                    }
                }

                FxCardDeckWireframe(
                    reverbOn = config.reverbEnabled,
                    activeCount = activeList.size,
                )
            }
        }

        // Rounded obsidian sheet
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(topStart = LabSheetTopRadius, topEnd = LabSheetTopRadius))
                .background(LabSheetBg),
            contentAlignment = Alignment.TopCenter,
        ) {
            val isWide = maxWidth >= 720.dp

            LazyColumn(
                modifier = Modifier.widthIn(max = 1040.dp).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (config.vocalMode == 1 || config.vocalMode == 2) {
                    item(key = "fx_vocal_mode_warning") {
                        VocalModeWarningBanner(
                            vocalMode = config.vocalMode,
                            onTurnOff = {
                                onConfigChange(
                                    config.copy(
                                        vocalMode = 0,
                                        vocalLevelPct = 100,
                                        instrumentalLevelPct = 100,
                                    ),
                                )
                            },
                        )
                    }
                }
                // Presets row
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SectionEyebrow("QUICK PRESETS")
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
                                    .background(LabPillBg)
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
                                Text("+", color = LabTextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Light)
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
                                active = config.reverbEnabled && config.reverbPreset == ReverbPreset.HALL && !config.eightDEnabled,
                                onClick = {
                                    onConfigChange(
                                        config.copy(
                                            reverbEnabled = true,
                                            eightDEnabled = false,
                                            reverbPreset = ReverbPreset.HALL,
                                            reverbMixPct = ReverbPreset.HALL.mixPct,
                                            reverbRoomPct = -1,
                                            reverbDampPct = -1,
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

                // 3D Sims + 8D Audio (2-col on desktop, stacked on mobile)
                if (isWide) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            ThreeDSimsCard(
                                config = config,
                                onConfigChange = onConfigChange,
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                            )
                            EightDAudioCard(
                                config = config,
                                onConfigChange = onConfigChange,
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                            )
                        }
                    }
                } else {
                    item {
                        ThreeDSimsCard(
                            config = config,
                            onConfigChange = onConfigChange,
                        )
                    }
                    item {
                        EightDAudioCard(
                            config = config,
                            onConfigChange = onConfigChange,
                        )
                    }
                }

                // Reverb card
                item {
                    BentoCard(
                        title = "Reverb",
                        subtitle = "Algorithmic acoustic spaces & stereo spread",
                        enabled = config.reverbEnabled,
                        onToggle = { onConfigChange(config.copy(reverbEnabled = it)) },
                    ) {
                        val activeRoomPct = if (config.reverbRoomPct in 0..100) config.reverbRoomPct else config.reverbPreset.roomPct
                        val activeDampPct = if (config.reverbDampPct in 0..100) config.reverbDampPct else config.reverbPreset.dampPct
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
                                                reverbEnabled = true,
                                                reverbPreset = preset,
                                                reverbMixPct = preset.mixPct,
                                                reverbRoomPct = preset.roomPct,
                                                reverbDampPct = preset.dampPct,
                                            ),
                                        )
                                    },
                                )
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        if (isWide) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(20.dp),
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    CapsuleSliderRow(
                                        label = "Mix",
                                        valueText = "${config.reverbMixPct}%",
                                        value = config.reverbMixPct.toFloat(),
                                        valueRange = 0f..100f,
                                        enabled = config.reverbEnabled,
                                        onValueChange = { onConfigChange(config.copy(reverbMixPct = it.toInt())) },
                                    )
                                    CapsuleSliderRow(
                                        label = "Room size",
                                        valueText = "$activeRoomPct%",
                                        value = activeRoomPct.toFloat(),
                                        valueRange = 0f..100f,
                                        enabled = config.reverbEnabled,
                                        onValueChange = { onConfigChange(config.copy(reverbRoomPct = it.toInt())) },
                                    )
                                    CapsuleSliderRow(
                                        label = "Damping",
                                        valueText = "$activeDampPct%",
                                        value = activeDampPct.toFloat(),
                                        valueRange = 0f..100f,
                                        enabled = config.reverbEnabled,
                                        onValueChange = { onConfigChange(config.copy(reverbDampPct = it.toInt())) },
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    SectionEyebrow("FINE TUNE")
                                    CapsuleSliderRow(
                                        label = "Dry",
                                        valueText = "${(100 - (config.reverbMixPct * 0.42f).toInt()).coerceIn(45, 100)}%",
                                        value = (100 - (config.reverbMixPct * 0.42f).toInt()).coerceIn(45, 100).toFloat(),
                                        valueRange = 0f..100f,
                                        enabled = config.reverbEnabled,
                                        onValueChange = { dryPct ->
                                            val mixFromDry = (((100f - dryPct.coerceIn(45f, 100f)) / 0.42f)).toInt().coerceIn(0, 100)
                                            onConfigChange(config.copy(reverbMixPct = mixFromDry))
                                        },
                                    )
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
                        } else {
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
                                valueText = "$activeRoomPct%",
                                value = activeRoomPct.toFloat(),
                                valueRange = 0f..100f,
                                enabled = config.reverbEnabled,
                                onValueChange = { onConfigChange(config.copy(reverbRoomPct = it.toInt())) },
                            )
                            Spacer(Modifier.height(12.dp))
                            CapsuleSliderRow(
                                label = "Damping",
                                valueText = "$activeDampPct%",
                                value = activeDampPct.toFloat(),
                                valueRange = 0f..100f,
                                enabled = config.reverbEnabled,
                                onValueChange = { onConfigChange(config.copy(reverbDampPct = it.toInt())) },
                            )
                            Spacer(Modifier.height(14.dp))
                            SectionEyebrow("FINE TUNE")
                            Spacer(Modifier.height(10.dp))
                            CapsuleSliderRow(
                                label = "Dry",
                                valueText = "${(100 - (config.reverbMixPct * 0.42f).toInt()).coerceIn(45, 100)}%",
                                value = (100 - (config.reverbMixPct * 0.42f).toInt()).coerceIn(45, 100).toFloat(),
                                valueRange = 0f..100f,
                                enabled = config.reverbEnabled,
                                onValueChange = { dryPct ->
                                    val mixFromDry = (((100f - dryPct.coerceIn(45f, 100f)) / 0.42f)).toInt().coerceIn(0, 100)
                                    onConfigChange(config.copy(reverbMixPct = mixFromDry))
                                },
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
                }

                item { DolbyAndExtrasCards(config = config, onConfigChange = onConfigChange) }

                item {
                    BentoCard(
                        title = "Mono Audio",
                        subtitle = "Combines left and right channels into one unified signal",
                        enabled = config.monoEnabled,
                        onToggle = { onConfigChange(config.copy(monoEnabled = it)) },
                    ) {}
                }
            }
        }
    }
}

@Composable
private fun ThreeDSimsCard(
    config: AudioLabConfig,
    onConfigChange: (AudioLabConfig) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LabCardRadius))
            .background(LabCardBg)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Text(
                    text = "3D Sims",
                    color = LabTextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Spatial stage expansion",
                    color = LabMutedText,
                    fontSize = 12.sp,
                )
            }
            WhitePillToggle(
                checked = config.widening3dEnabled,
                onCheckedChange = { onConfigChange(config.copy(widening3dEnabled = it)) },
            )
        }
        ThreeDSimsCubeCanvas(
            enabled = config.widening3dEnabled,
            widthPct = config.spatialWidthPct,
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp),
        )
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

@Composable
private fun EightDAudioCard(
    config: AudioLabConfig,
    onConfigChange: (AudioLabConfig) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LabCardRadius))
            .background(LabCardBg)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Text(
                    text = "8D Audio",
                    color = LabTextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Rotating soundfield orbit",
                    color = LabMutedText,
                    fontSize = 12.sp,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(LabPillBg)
                        .clickable {
                            onConfigChange(
                                config.copy(
                                    eightDPreset = EightDPreset.BALANCED,
                                    eightDSpeedHz = EightDPreset.BALANCED.speedHz,
                                ),
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Reset 8D speed",
                        tint = LabSecondaryText,
                        modifier = Modifier.size(14.dp),
                    )
                }
                WhitePillToggle(
                    checked = config.eightDEnabled,
                    onCheckedChange = { onConfigChange(config.copy(eightDEnabled = it)) },
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(LabWellBg)
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            EightDOrbitCanvas(
                enabled = config.eightDEnabled,
                speedHz = config.eightDSpeedHz,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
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

@Composable
private fun LabSubPageScaffold(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    headerTrailing: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                modifier = Modifier
                    .widthIn(max = 1040.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    BackCircleButton(onClick = onBack)
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = title,
                            color = LabTextPrimary,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.5).sp,
                        )
                        if (subtitle != null) {
                            Text(
                                text = subtitle,
                                color = LabSecondaryText,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                headerTrailing()
            }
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
    val others = (activeCount - 1).coerceAtLeast(0)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = when {
                activeCount == 0 -> "all bypassed"
                others > 0 -> if (others == 1) "and 1 other" else "and $others others"
                else -> "1 active"
            },
            color = LabSecondaryText,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
        )
        // Richer stacked translucent REVERB card deck matching audio_fx.jpg
        Box(
            modifier = Modifier
                .width(172.dp)
                .height(114.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            // Back card 3
            Box(
                modifier = Modifier
                    .offset(x = 24.dp, y = (-2).dp)
                    .width(114.dp)
                    .height(104.dp)
                    .rotate(10f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0x66121216))
                    .padding(1.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(Color(0xAA0C0C10)),
            )
            // Back card 2 (NORMALIZER peeking)
            Box(
                modifier = Modifier
                    .offset(x = 12.dp, y = (-1).dp)
                    .width(116.dp)
                    .height(106.dp)
                    .rotate(5f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0x40FFFFFF))
                    .padding(1.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(Color(0xFF131317)),
                contentAlignment = Alignment.TopEnd,
            ) {
                Text(
                    text = "NORMALIZER",
                    color = Color(0x88E4E4EA),
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .offset(x = 14.dp, y = 40.dp)
                        .rotate(90f),
                )
            }
            // Front translucent REVERB card
            Box(
                modifier = Modifier
                    .offset(x = (-14).dp, y = 2.dp)
                    .width(120.dp)
                    .height(108.dp)
                    .rotate(-4f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0x38FFFFFF))
                    .padding(1.dp)
                    .clip(RoundedCornerShape(17.dp))
                    .background(Color(0xEE1A1A1F))
                    .padding(horizontal = 12.dp, vertical = 12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().align(Alignment.TopStart),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (reverbOn) "ON" else "OFF",
                        color = if (reverbOn) LabStatusGreen else Color(0xFF8A8A96),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                    )
                    Text(
                        text = "${activeCount.coerceAtLeast(1)} of 4",
                        color = Color(0xFF7A7A86),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Text(
                    text = "REVERB",
                    color = Color(0xD9F5F5F7),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.align(Alignment.CenterStart),
                )
            }
        }
    }
}

@Composable
private fun VocalModeWarningBanner(
    vocalMode: Int,
    onTurnOff: () -> Unit,
) {
    val isAcapella = vocalMode == 2
    val title = if (isAcapella) {
        "Acapella mode active"
    } else {
        "Karaoke mode active"
    }
    val description = if (isAcapella) {
        "Instruments are heavily muted — songs may sound thin or isolated."
    } else {
        "Center vocals are heavily reduced — songs may sound hollow."
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF211A0B))
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(LabStatusAmber.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Warning,
                contentDescription = null,
                tint = LabStatusAmber,
                modifier = Modifier.size(20.dp),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                color = Color(0xFFFDE68A),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = description,
                color = Color(0xFFD6B97A),
                fontSize = 12.sp,
                lineHeight = 16.sp,
            )
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(LabStatusAmber)
                .clickable(onClick = onTurnOff)
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Text(
                text = "Turn Off",
                color = Color(0xFF0A0A0C),
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}

@Composable
private fun StudioHubCard(
    title: String,
    subtitle: String,
    statusText: String,
    active: Boolean,
    showStatusDot: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    art: @Composable (isHovered: Boolean) -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val cardColor by animateColorAsState(
        targetValue = if (isHovered) LabElevatedBg else LabCardBg,
        animationSpec = tween(160),
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(184.dp)
            .clip(RoundedCornerShape(LabCardRadius))
            .background(cardColor)
            .border(1.dp, LabCardBorder, RoundedCornerShape(LabCardRadius))
            .hoverable(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight(),
            contentAlignment = Alignment.CenterEnd,
        ) {
            art(isHovered)
        }

        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .fillMaxWidth(0.68f)
                .padding(horizontal = 24.dp, vertical = 22.dp),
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
                            .background(if (active) LabStatusGreen else Color(0xFF42424E)),
                    )
                }
                Text(
                    text = statusText,
                    color = if (active && showStatusDot) LabStatusGreen else LabSecondaryText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    color = LabTextPrimary,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                )
                Text(
                    text = subtitle,
                    color = LabMutedText,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun EqualizerWireframeArt(
    active: Boolean,
    cardBg: Color,
    modifier: Modifier = Modifier,
) {
    val strokeColor = if (active) Color(0xFF8C8C9B) else Color(0xFF42424C)
    Canvas(modifier = modifier) {
        val sw = 3.2.dp.toPx()
        val rectW = size.width * 0.88f
        val rectH = size.height * 1.16f
        val left = (size.width - rectW) / 2f
        val top = (size.height - rectH) / 2f + 12.dp.toPx()
        val r = 28.dp.toPx()

        rotate(degrees = -14f, pivot = Offset(size.width * 0.52f, size.height * 0.54f)) {
            drawRoundRect(
                color = strokeColor,
                topLeft = Offset(left, top),
                size = Size(rectW, rectH),
                cornerRadius = CornerRadius(r, r),
                style = Stroke(width = sw),
            )
            val xs = listOf(left + rectW * 0.25f, left + rectW * 0.50f, left + rectW * 0.75f)
            val knobs = listOf(0.56f, 0.38f, 0.62f)
            val knobR = 13.dp.toPx()
            for (i in xs.indices) {
                val x = xs[i]
                drawLine(
                    color = strokeColor,
                    start = Offset(x, top + 20.dp.toPx()),
                    end = Offset(x, top + rectH - 20.dp.toPx()),
                    strokeWidth = sw,
                    cap = StrokeCap.Round,
                )
                val cy = top + rectH * knobs[i]
                drawCircle(color = cardBg, radius = knobR, center = Offset(x, cy))
                drawCircle(color = strokeColor, radius = knobR, center = Offset(x, cy), style = Stroke(width = sw))
            }
        }
    }
}

@Composable
private fun OutlinedFxWireframeArt(active: Boolean, modifier: Modifier = Modifier) {
    val strokeColor = if (active) Color(0xFF9494A2) else Color(0xFF42424C)
    Canvas(modifier = modifier) {
        val sw = 2.4.dp.toPx()
        val h = size.height * 0.94f
        val topY = size.height * 0.03f
        val slant = h * 0.22f
        val t = h * 0.072f

        val fx = size.width * 0.06f
        val fW = h * 0.52f
        val fMidY = topY + h * 0.44f
        val fPath = Path().apply {
            moveTo(fx + slant, topY)
            lineTo(fx + slant + fW, topY)
            lineTo(fx + slant + fW - t * 0.22f, topY + t)
            lineTo(fx + slant + t * 0.85f, topY + t)
            val midSlant = slant * (1f - (fMidY - topY) / h)
            lineTo(fx + midSlant + t * 0.85f, fMidY)
            lineTo(fx + midSlant + fW * 0.82f, fMidY)
            lineTo(fx + midSlant + fW * 0.82f - t * 0.22f, fMidY + t)
            lineTo(fx + midSlant + t * 0.65f, fMidY + t)
            lineTo(fx + t, topY + h)
            lineTo(fx, topY + h)
            close()
        }
        drawPath(fPath, color = strokeColor, style = Stroke(width = sw, join = StrokeJoin.Miter))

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
        val colorA = if (active) Color(0xFFB4B4C2) else Color(0xFF5A5A68)
        val colorB = if (active) Color(0xFF6B6B78) else Color(0xFF3E3E48)
        val pathA = Path().apply {
            moveTo(w * 0.06f, h * 0.14f)
            cubicTo(w * 0.44f, h * 0.14f, w * 0.56f, h * 0.86f, w * 0.94f, h * 0.86f)
        }
        val pathB = Path().apply {
            moveTo(w * 0.06f, h * 0.86f)
            cubicTo(w * 0.44f, h * 0.86f, w * 0.56f, h * 0.14f, w * 0.94f, h * 0.14f)
        }
        val sw = 3.0.dp.toPx()
        drawPath(pathA, color = colorA, style = Stroke(width = sw, cap = StrokeCap.Round))
        drawPath(pathB, color = colorB, style = Stroke(width = sw, cap = StrokeCap.Round))
    }
}

@Composable
private fun UsbCWireframeArt(active: Boolean, modifier: Modifier = Modifier) {
    val strokeColor = if (active) LabStatusGreen.copy(alpha = 0.78f) else Color(0xFF545460)
    Canvas(modifier = modifier) {
        val sw = 2.8.dp.toPx()
        val shellW = size.width * 0.44f
        val shellH = size.height * 0.54f
        val shellX = size.width * 0.24f
        val shellY = size.height * 0.24f
        drawRoundRect(
            color = strokeColor,
            topLeft = Offset(shellX, shellY),
            size = Size(shellW, shellH),
            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
            style = Stroke(width = sw),
        )
        // Subtle inner contact pins
        val pinX = shellX + shellW * 0.34f
        drawLine(
            color = strokeColor.copy(alpha = 0.6f),
            start = Offset(pinX, shellY + shellH * 0.36f),
            end = Offset(pinX + shellW * 0.32f, shellY + shellH * 0.36f),
            strokeWidth = 1.6.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawLine(
            color = strokeColor.copy(alpha = 0.6f),
            start = Offset(pinX, shellY + shellH * 0.64f),
            end = Offset(pinX + shellW * 0.32f, shellY + shellH * 0.64f),
            strokeWidth = 1.6.dp.toPx(),
            cap = StrokeCap.Round,
        )
        val tipW = size.width * 0.14f
        val tipH = shellH * 0.54f
        drawRoundRect(
            color = strokeColor,
            topLeft = Offset(shellX - tipW + 2f, shellY + (shellH - tipH) / 2f),
            size = Size(tipW, tipH),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
            style = Stroke(width = sw),
        )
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
        val step = 16.dp.toPx()
        val radius = 0.85.dp.toPx()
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
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val bg by animateColorAsState(
        targetValue = if (isHovered && interactive) Color(0xFF2B2B36) else LabElevatedBg,
        animationSpec = tween(140),
    )
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(bg)
            .then(
                if (interactive) {
                    Modifier
                        .hoverable(interactionSource)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = onClick,
                        )
                } else {
                    Modifier
                },
            ),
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
                color = LabTextPrimary,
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
            .background(if (active) LabStatusGreen.copy(alpha = 0.14f) else LabPillBg)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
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
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.7.sp,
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
 * Thumbless 6.dp capsule slider bar — #F5F5F7 filled track on #26262F unfilled track.
 */
@Composable
internal fun CapsuleSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    activeColor: Color = LabTextPrimary,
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
                .height(5.dp),
        ) {
            val r = CornerRadius(size.height / 2f, size.height / 2f)
            drawRoundRect(
                color = if (enabled) inactiveColor else inactiveColor.copy(alpha = 0.45f),
                cornerRadius = r,
            )
            if (fraction > 0f) {
                drawRoundRect(
                    color = if (enabled) Color(0xFFFFFFFF).takeIf { activeColor == LabTextPrimary } ?: activeColor else activeColor.copy(alpha = 0.35f),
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
    activeColor: Color = LabTextPrimary,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                color = if (enabled) LabTextPrimary else LabMutedText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = valueText,
                color = if (enabled) LabTextPrimary else LabMutedText,
                fontSize = 13.sp,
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
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val bgColor by animateColorAsState(
        targetValue = when {
            selected -> Color(0xFF21212A)
            isHovered -> LabElevatedBg
            else -> LabCardBg
        },
        animationSpec = tween(150),
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LabCardRadius))
            .background(bgColor)
            .hoverable(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 22.dp, vertical = 20.dp),
    ) {
        if (isCrossMix) {
            WaveformXArt(
                active = selected,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(84.dp)
                    .height(48.dp)
                    .alpha(if (selected) 0.92f else 0.48f),
            )
        }
        Column(
            modifier = Modifier.fillMaxWidth(if (isCrossMix) 0.72f else 1f),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(title, color = LabTextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                if (selected) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(LabTextPrimary)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = "ACTIVE",
                            color = LabSheetBg,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp,
                        )
                    }
                }
            }
            Text(subtitle, color = LabSecondaryText, fontSize = 12.sp)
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

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val isWide = maxWidth >= 700.dp
        LazyColumn(
            modifier = Modifier.widthIn(max = 1040.dp).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("DAC & Signal Path", color = LabTextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(LabStatusAmber.copy(alpha = 0.14f))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = "BETA",
                            color = LabStatusAmber,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp,
                        )
                    }
                }
            }
            item {
                BentoCard(
                    title = "Bit-Perfect Passthrough",
                    subtitle = "Bypasses EQ, spatial FX, and limiter for pure uncolored output",
                    enabled = config.bitPerfect,
                    onToggle = { onConfigChange(config.copy(bitPerfect = it)) },
                ) {}
            }
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(LabCardRadius))
                        .background(LabCardBg)
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Signal integrity",
                                color = LabTextPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = if (telemetry != null) {
                                    "Live Rust telemetry · ${telemetry.bpm.toInt()} BPM · ${telemetry.vocalPct}% vocal"
                                } else {
                                    "Live Rust telemetry · waiting for stream"
                                },
                                color = LabSecondaryText,
                                fontSize = 12.sp,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "$score",
                                color = scoreColor,
                                fontSize = 30.sp,
                                fontWeight = FontWeight.Black,
                            )
                            Text(
                                text = "/100",
                                color = LabMutedText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(bottom = 5.dp),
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

                    if (isWide) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            for (rowIdx in 0..1) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    SignalIntegrityCheckRow(checks[rowIdx * 2], Modifier.weight(1f))
                                    SignalIntegrityCheckRow(checks[rowIdx * 2 + 1], Modifier.weight(1f))
                                }
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            checks.forEach { row -> SignalIntegrityCheckRow(row) }
                        }
                    }
                }
            }
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(LabCardRadius))
                        .background(LabCardBg)
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SectionEyebrow("FLAC SERVERS (MONOCHROME)")
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = serverInput,
                            onValueChange = onServerInputChange,
                            placeholder = {
                                Text(
                                    "https://monochrome-instance.example",
                                    color = LabMutedText,
                                    fontSize = 12.sp,
                                )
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
                            label = "Add",
                            active = true,
                            onClick = onAddServer,
                        )
                    }
                    if (monochromeServers.isEmpty()) {
                        Text(
                            text = "No lossless servers configured yet. Add a Monochrome instance URL above.",
                            color = LabMutedText,
                            fontSize = 12.sp,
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
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = url,
                                color = LabTextPrimary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (statusLabel.isNotEmpty() && onProbeServer != null) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(statusColor.copy(alpha = 0.14f))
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
private fun SignalIntegrityCheckRow(
    row: SignalCheckRow,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(LabWellBg)
            .padding(horizontal = 14.dp, vertical = 12.dp),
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
            modifier = Modifier.width(56.dp),
        )
        Text(
            text = row.value,
            color = LabTextPrimary,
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
    if (config.vocalMode == 1) add("KARAOKE")
    else if (config.vocalMode == 2) add("ACAPELLA")
    else if (config.vocalMode != 0) add("VOCAL SEP")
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
    subtitle: String? = null,
    showToggle: Boolean = true,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LabCardRadius))
            .background(LabCardBg)
            .border(1.dp, LabCardBorder, RoundedCornerShape(LabCardRadius))
            .padding(20.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f).padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    color = LabTextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        color = LabMutedText,
                        fontSize = 12.sp,
                    )
                }
            }
            if (showToggle) WhitePillToggle(checked = enabled, onCheckedChange = onToggle)
        }
        Spacer(Modifier.height(10.dp))
        content()
    }
}

/**
 * Tactile 56×32.dp pill toggle — high-contrast emerald ON track with crisp white thumb.
 */
@Composable
fun WhitePillToggle(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val trackColor by animateColorAsState(
        targetValue = if (checked) Color(0xFF22C55E) else Color(0xFF242428),
        animationSpec = tween(170),
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) Color(0xFFFFFFFF) else Color(0xFF8E8E98),
        animationSpec = tween(170),
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 27.dp else 3.dp,
        animationSpec = tween(170),
    )
    Box(
        modifier = Modifier
            .width(56.dp)
            .height(32.dp)
            .clip(RoundedCornerShape(50))
            .background(trackColor)
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            ),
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
            .clip(RoundedCornerShape(50))
            .background(bg)
            .hoverable(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 9.dp),
    ) {
        Text(
            text = label,
            color = if (active) LabSheetBg else LabTextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

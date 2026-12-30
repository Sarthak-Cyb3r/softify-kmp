package com.softify.feature.audiolab

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Waves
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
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

private enum class LabPage(val label: String) {
    HUB("Hub"),
    EQUALIZER("Equalizer"),
    FX("Audio FX"),
    TRANSITION("Transition"),
    SIGNAL("Signal Path"),
}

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
        // Top header + pill tabs matching DESIGN.md §3.3
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Audio Lab", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            if (config.bitPerfect) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0x224ADE80))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text("BIT-PERFECT", color = Color(0xFF4ADE80), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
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
                        BentoCard(title = "Equalizer", enabled = config.eqEnabled, onToggle = { onConfigChange(config.copy(eqEnabled = it)) }) {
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
                                Text("%+.1f dB".format(config.preampDb), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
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
                        Column(Modifier.padding(bottom = 4.dp)) {
                            Text("Audio", color = Color(0xFF8E8E93), fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                            Text("FX", color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.Black, lineHeight = 46.sp)
                        }
                    }
                    item {
                        BentoCard(title = "3D Sims", enabled = config.widening3dEnabled, onToggle = { onConfigChange(config.copy(widening3dEnabled = it)) }) {
                            ThreeDSimsCubeCanvas(enabled = config.widening3dEnabled, widthPct = config.spatialWidthPct)
                            Slider(
                                value = config.spatialWidthPct.toFloat(),
                                valueRange = 0f..100f,
                                onValueChange = { onConfigChange(config.copy(spatialWidthPct = it.toInt())) },
                                colors = whiteSliderColors(),
                            )
                        }
                    }
                    item {
                        BentoCard(title = "Reverb", enabled = config.reverbEnabled, onToggle = { onConfigChange(config.copy(reverbEnabled = it)) }) {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                for (preset in ReverbPreset.entries) {
                                    PillButton(
                                        label = preset.name.lowercase().replaceFirstChar { it.uppercase() },
                                        active = config.reverbPreset == preset,
                                        onClick = { onConfigChange(config.copy(reverbPreset = preset, reverbMixPct = preset.mixPct)) },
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
                                        Text("Mix", color = Color.White, fontSize = 13.sp)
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
                        BentoCard(title = "8D Audio", enabled = config.eightDEnabled, onToggle = { onConfigChange(config.copy(eightDEnabled = it)) }) {
                            Text("Rotating spatial sound that moves around you", color = AudioLabPalette.PillInactiveFg, fontSize = 12.sp)
                            Spacer(Modifier.height(6.dp))
                            EightDOrbitCanvas(enabled = config.eightDEnabled, speedHz = config.eightDSpeedHz)
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                for (preset in EightDPreset.entries) {
                                    PillButton(
                                        label = preset.name.lowercase().replaceFirstChar { it.uppercase() },
                                        active = config.eightDPreset == preset,
                                        onClick = { onConfigChange(config.copy(eightDPreset = preset, eightDSpeedHz = preset.speedHz)) },
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Rotation speed", color = AudioLabPalette.PillInactiveFg, fontSize = 12.sp)
                                Text("%.2f Hz".format(config.eightDSpeedHz), color = Color.White, fontSize = 12.sp)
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
                        BentoCard(title = "Mono Audio", enabled = config.monoEnabled, onToggle = { onConfigChange(config.copy(monoEnabled = it)) }) {
                            Text("Combines left and right channels into one signal", color = AudioLabPalette.PillInactiveFg, fontSize = 12.sp)
                        }
                    }
                }
                LabPage.TRANSITION -> LazyColumn(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    item {
                        BentoCard(
                            title = "Crossfade / Crossmix",
                            enabled = config.crossfadeMs > 0,
                            onToggle = { onConfigChange(config.copy(crossfadeMs = if (it) 6000 else 0, gapless = true)) },
                        ) {
                            Text("Mochy equal-power vocal-overlap S-curve with bass cut", color = AudioLabPalette.PillInactiveFg, fontSize = 12.sp)
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                listOf(0 to "Gapless", 3000 to "Short (3s)", 6000 to "Medium (6s)", 10000 to "Long (10s)").forEach { (ms, lbl) ->
                                    PillButton(
                                        label = lbl,
                                        active = config.crossfadeMs == ms,
                                        onClick = { onConfigChange(config.copy(crossfadeMs = ms, gapless = true)) },
                                    )
                                }
                            }
                        }
                    }
                }
                LabPage.SIGNAL -> LazyColumn(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    item {
                        BentoCard(title = "Bit-Perfect Passthrough", enabled = config.bitPerfect, onToggle = { onConfigChange(config.copy(bitPerfect = it)) }) {
                            Text("Bypasses EQ, spatial FX, and limiter for pure output", color = AudioLabPalette.PillInactiveFg, fontSize = 12.sp)
                        }
                    }
                    item {
                        Surface(
                            shape = RoundedCornerShape(AudioLabPalette.CardRadius),
                            color = AudioLabPalette.Card,
                            border = BorderStroke(AudioLabPalette.BorderWidth, AudioLabPalette.CardBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("SIGNAL INTEGRITY", color = Color(0xFF8E8E93), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                                SignalRow("Path", if (config.bitPerfect) "Bit-Perfect Passthrough" else "Rust sfy-dsp Pipeline")
                                SignalRow("Source", "FLAC (Monochrome) → 320k AAC → YT Music")
                                SignalRow("Live Telemetry", if (telemetry != null) "${telemetry.bpm.toInt()} BPM · ${telemetry.vocalPct}% vocal" else "Active")
                            }
                        }
                    }
                    item {
                        Surface(
                            shape = RoundedCornerShape(AudioLabPalette.CardRadius),
                            color = AudioLabPalette.Card,
                            border = BorderStroke(AudioLabPalette.BorderWidth, AudioLabPalette.CardBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("FLAC SERVERS (MONOCHROME)", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = serverInput,
                                        onValueChange = { serverInput = it },
                                        placeholder = { Text("https://monochrome-instance.example") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                    PillButton(
                                        label = "Add",
                                        active = true,
                                        onClick = {
                                            if (serverInput.startsWith("http")) {
                                                onAddServer(serverInput)
                                                serverInput = ""
                                            }
                                        },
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
                                        ServerProbeStatus.REACHABLE -> Color(0xFF4ADE80)
                                        ServerProbeStatus.AUTH_REQUIRED -> Color(0xFFFACC15)
                                        ServerProbeStatus.RATE_LIMITED -> Color(0xFFFB923C)
                                        ServerProbeStatus.UNREACHABLE -> Color(0xFFFB7185)
                                        null -> AudioLabPalette.PillInactiveFg
                                    }
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(url, color = Color.White, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                        if (statusLabel.isNotEmpty() && onProbeServer != null) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(50))
                                                    .background(statusColor.copy(alpha = 0.16f))
                                                    .clickable {
                                                        scope.launch {
                                                            val res = onProbeServer(url)
                                                            probeResults = probeResults + (url to res)
                                                        }
                                                    }
                                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                            ) {
                                                Text(statusLabel, color = statusColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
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
        }
    }
}

@Composable
private fun LabHubView(config: AudioLabConfig, onSelect: (LabPage) -> Unit) {
    val fxActive = config.eightDEnabled || config.reverbEnabled || config.widening3dEnabled || config.dolbyAtmosEnabled
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            HubCard("Equalizer", "10-band curve, presets & AutoEq", Icons.Rounded.Equalizer, config.eqEnabled, Modifier.weight(1f)) { onSelect(LabPage.EQUALIZER) }
            HubCard("Audio FX", "3D Sims, 8D Orbit, Reverb & Dolby", Icons.Rounded.GraphicEq, fxActive, Modifier.weight(1f)) { onSelect(LabPage.FX) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            HubCard("Transition", "Gapless & Mochy Crossmix curve", Icons.Rounded.Waves, config.crossfadeMs > 0, Modifier.weight(1f)) { onSelect(LabPage.TRANSITION) }
            HubCard("Signal Path", "DAC, Bit-Perfect & FLAC servers", Icons.Rounded.Memory, config.bitPerfect, Modifier.weight(1f)) { onSelect(LabPage.SIGNAL) }
        }
    }
}

@Composable
private fun HubCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .height(132.dp)
            .clip(RoundedCornerShape(AudioLabPalette.CardRadius))
            .background(AudioLabPalette.Card)
            .border(1.dp, AudioLabPalette.CardBorder, RoundedCornerShape(AudioLabPalette.CardRadius))
            .clickable { onClick() }
            .padding(20.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(26.dp))
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(if (active) Color(0xFF4ADE80) else Color(0xFF3A3A40)),
            )
        }
        Column {
            Text(title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = AudioLabPalette.PillInactiveFg, fontSize = 12.sp)
        }
    }
}

@Composable
private fun SignalRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Color(0xFF8E8E93), fontSize = 12.sp)
        Text(value, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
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
        color = AudioLabPalette.Card,
        border = BorderStroke(AudioLabPalette.BorderWidth, AudioLabPalette.CardBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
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
    Box(
        modifier = Modifier
            .width(48.dp)
            .height(28.dp)
            .clip(RoundedCornerShape(50))
            .background(if (checked) Color.White else AudioLabPalette.Well)
            .clickable { onCheckedChange(!checked) }
            .padding(3.dp),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(if (checked) Color.Black else Color(0xFF8E8E93)),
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

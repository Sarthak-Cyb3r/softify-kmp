package com.softify.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.softify.core.design.SoftifyTokens
import com.softify.data.updater.ReleaseUpdate
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    auroraGlass: Boolean,
    rustEngineActive: Boolean,
    onToggleAuroraGlass: (Boolean) -> Unit,
    onOpenAudioLab: () -> Unit,
    onCheckUpdates: (suspend () -> ReleaseUpdate?)? = null,
    onOpenWrapped: () -> Unit = {},
) {
    val tokens = SoftifyTokens.current
    val scope = rememberCoroutineScope()
    var updateStatus by remember { mutableStateOf<String?>(null) }
    Column(
        modifier = Modifier.fillMaxSize().background(tokens.background).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Settings", color = tokens.textPrimary, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Row(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(tokens.card).padding(18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("Aurora Glass Theme", color = tokens.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text("Translucent elevated surfaces over #0E0E11 canvas", color = tokens.textSecondary, fontSize = 12.sp)
            }
            Switch(checked = auroraGlass, onCheckedChange = onToggleAuroraGlass)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(tokens.card)
                .clickable { onOpenAudioLab() }
                .padding(18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("Audio Lab", color = tokens.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text("Equalizer, 3D widening, 8D, reverb, crossmix & FLAC servers", color = tokens.textSecondary, fontSize = 12.sp)
            }
            Text("Open →", color = tokens.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        Column(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(tokens.card).padding(18.dp),
        ) {
            Text("Audio Engine", color = tokens.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(
                text = if (rustEngineActive) "Rust sfy-audio + sfy-dsp active (libsoftify_capi.so)" else "Native library not loaded",
                color = if (rustEngineActive) tokens.accentCyan else tokens.error,
                fontSize = 12.sp,
            )
            Text("Fresh SQLite schema · Kotlin + Compose Multiplatform Desktop", color = tokens.textMuted, fontSize = 11.sp)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(tokens.card)
                .clickable { onOpenWrapped() }
                .padding(18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("Softify Wrapped", color = tokens.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text("View listening stats, top artists & most replayed tracks", color = tokens.textSecondary, fontSize = 12.sp)
            }
            Text("View →", color = tokens.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        if (onCheckUpdates != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(tokens.card)
                    .clickable {
                        scope.launch {
                            updateStatus = "Checking GitHub Releases..."
                            val rel = onCheckUpdates()
                            updateStatus = if (rel != null) "Latest: ${rel.tag} (${rel.url})" else "No releases published yet"
                        }
                    }
                    .padding(18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Check for Updates", color = tokens.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(updateStatus ?: "Checks Sarthak-Cyb3r/softify-kmp releases", color = tokens.textSecondary, fontSize = 12.sp)
                }
                Text("Check →", color = tokens.accentCyan, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

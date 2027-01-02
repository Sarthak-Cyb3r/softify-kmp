package com.softify.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

private val ToolSurface = Color(0xFF141418)
private val ToolCard = Color(0xFF1F1F26)
private val ToolText = Color(0xFFF5F5F7)
private val ToolSub = Color(0xFF9A9AA3)
private val ToolGreen = Color(0xFF4ADE80)

val LYRICS_PROVIDER_NAMES = listOf(
    "LRCLib",
    "SimpMusic",
    "Unison",
    "LyricsPlus",
    "NetEase",
    "KuGou",
    "JioSaavn",
    "Genius",
)

@Composable
fun LyricsProviderDialog(
    activeProvider: String?,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    ToolModalShell(title = "Lyrics provider", onDismiss = onDismiss) {
        LYRICS_PROVIDER_NAMES.forEach { name ->
            val selected = activeProvider?.contains(name, ignoreCase = true) == true
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (selected) Color(0xFF26332B) else ToolCard)
                    .clickable {
                        onSelect(name)
                        onDismiss()
                    }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(name, color = ToolText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                if (selected) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("In use", color = ToolGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Icon(Icons.Rounded.Check, null, tint = ToolGreen, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun LyricsOffsetDialog(
    offsetMs: Long,
    onChange: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    ToolModalShell(title = "Lyrics offset", onDismiss = onDismiss) {
        Text(
            text = if (offsetMs == 0L) "0 ms (synced)" else "${if (offsetMs > 0) "+" else ""}$offsetMs ms",
            color = ToolText,
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold,
        )
        Text(
            text = "Positive shifts lyrics earlier · Negative delays lyrics",
            color = ToolSub,
            fontSize = 12.sp,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(-500L to "-500", -100L to "-100", 0L to "Reset", 100L to "+100", 500L to "+500").forEach { (delta, label) ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (delta == 0L) Color(0xFF2B2B36) else ToolCard)
                        .clickable {
                            if (delta == 0L) onChange(0L) else onChange((offsetMs + delta).coerceIn(-5_000L, 5_000L))
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, color = ToolText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun SleepTimerDialog(
    activeLabel: String,
    onSelectMinutes: (Int) -> Unit,
    onSelectEndOfTrack: () -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
) {
    ToolModalShell(title = "Sleep timer", onDismiss = onDismiss) {
        Text("Current: $activeLabel", color = ToolSub, fontSize = 12.sp)
        val presets = listOf(15, 30, 45, 60)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            presets.forEach { mins ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ToolCard)
                        .clickable {
                            onSelectMinutes(mins)
                            onDismiss()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("${mins}m", color = ToolText, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ToolCard)
                    .clickable {
                        onSelectEndOfTrack()
                        onDismiss()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text("End of track", color = ToolText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF2B2226))
                    .clickable {
                        onCancel()
                        onDismiss()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text("Off", color = Color(0xFFFB7185), fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ToolModalShell(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xA6000000))
                .clickable(onClick = onDismiss)
                .padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 400.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(ToolSurface)
                    .clickable(onClick = {})
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(title, color = ToolText, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(ToolCard)
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = ToolSub, modifier = Modifier.size(16.dp))
                    }
                }
                content()
            }
        }
    }
}

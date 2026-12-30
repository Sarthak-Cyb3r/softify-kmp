package com.softify.feature.extras

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.softify.core.design.SoftifyTokens
import com.softify.core.model.Track

@Composable
fun WrappedDialog(
    history: List<Track>,
    likesCount: Int,
    onDismiss: () -> Unit,
) {
    val tokens = SoftifyTokens.current
    val totalMinutes = (history.sumOf { it.durationMs.coerceAtLeast(0L) } / 60_000L)
    val topArtists = history
        .flatMap { it.artist.split(',', '&').map { a -> a.trim() }.filter { a -> a.isNotEmpty() } }
        .groupingBy { it }
        .eachCount()
        .entries
        .sortedByDescending { it.value }
        .take(5)
    val topTracks = history
        .groupingBy { it.title to it.artist }
        .eachCount()
        .entries
        .sortedByDescending { it.value }
        .take(3)

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF28121B), Color(0xFF0E0E12))))
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("SOFTIFY WRAPPED", color = tokens.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp)
            Text("Your Listening Snapshot", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("Minutes", "$totalMinutes", Modifier.weight(1f))
                StatTile("Plays", "${history.size}", Modifier.weight(1f))
                StatTile("Liked", "$likesCount", Modifier.weight(1f))
            }

            if (topArtists.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Top Artists", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    topArtists.forEachIndexed { idx, (name, count) ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${idx + 1}. $name", color = tokens.textPrimary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${count}×", color = tokens.textSecondary, fontSize = 12.sp)
                        }
                    }
                }
            }

            if (topTracks.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Most Replayed", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    topTracks.forEachIndexed { idx, (meta, count) ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${idx + 1}. ${meta.first}", color = tokens.textPrimary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text("${count}×", color = tokens.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(50))
                    .background(Color.White)
                    .clickable { onDismiss() }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("Done", color = Color.Black, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x1EFFFFFF))
            .padding(vertical = 12.dp, horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(label, color = Color(0xFFB5B5BE), fontSize = 11.sp)
    }
}

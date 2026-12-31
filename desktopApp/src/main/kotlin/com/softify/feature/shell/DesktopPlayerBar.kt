package com.softify.feature.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.softify.core.design.SoftifyTokens
import com.softify.core.model.RepeatMode
import com.softify.playback.PlaybackUiState

@Composable
fun DesktopPlayerBar(
    state: PlaybackUiState,
    onOpenFullPlayer: () -> Unit,
    onTogglePlay: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onVolume: (Float) -> Unit,
    onToggleLike: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onOpenAudioLab: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val tokens = SoftifyTokens.current
    val track = state.currentTrack
    val dur = state.durationMs.coerceAtLeast(1L)
    val frac = (state.positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
    val liked = track != null && track.id in state.likedIds
    val bitrateKbps = (state.activeStream?.bitrateBps ?: 0) / 1000
    val codecLabel = state.activeStream?.codec?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }
    val codecBadge = when {
        codecLabel != null && bitrateKbps > 0 -> "$codecLabel · ${bitrateKbps}k"
        codecLabel != null -> codecLabel
        bitrateKbps > 0 -> "${bitrateKbps}k"
        else -> null
    }
    val progressBrush = if (state.isPlaying) {
        Brush.horizontalGradient(listOf(Color.White, tokens.statusLive))
    } else {
        Brush.horizontalGradient(listOf(Color(0xFFD1D1D6), Color.White))
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF0E0E0E)),
    ) {
        // Ultra-sleek 2.5dp top progress hairline (click anywhere to seek)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.5.dp)
                .background(Color(0xFF2C2C2E))
                .pointerInput(dur) {
                    detectTapGestures { offset ->
                        val ratio = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        onSeek((ratio * dur).toLong())
                    }
                },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(frac)
                    .height(2.5.dp)
                    .background(progressBrush),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(76.dp)
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Left: Artwork + metadata + codec pill + circular heart
            Row(
                modifier = Modifier
                    .weight(1.1f)
                    .clickable(enabled = track != null) { onOpenFullPlayer() },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(tokens.card)
                        .border(1.dp, Color(0x14FFFFFF), RoundedCornerShape(10.dp)),
                ) {
                    if (!track?.coverUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = track?.coverUrl,
                            contentDescription = track?.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(48.dp),
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = track?.title ?: "Nothing playing",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = track?.artist ?: "Pick a track to start listening",
                            color = tokens.textSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (codecBadge != null) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(Color(0x1AFFFFFF))
                                    .border(1.dp, Color(0x1FFFFFFF), RoundedCornerShape(50))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = codecBadge,
                                    color = Color.White,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.4.sp,
                                )
                            }
                        }
                    }
                }
                if (track != null) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1C1C1E))
                            .border(1.dp, Color(0x14FFFFFF), CircleShape)
                            .clickable { onToggleLike() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Like",
                            tint = if (liked) Color(0xFFFF5C77) else tokens.textSecondary,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
            }

            // Center: Transport + tabular timers
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = formatBarTime(state.positionMs),
                    color = tokens.textMuted,
                    fontSize = 11.sp,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    modifier = Modifier.padding(end = 6.dp),
                )
                IconButton(onClick = onToggleShuffle, modifier = Modifier.size(34.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = "Shuffle",
                            tint = if (state.shuffleEnabled) Color.White else tokens.textSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                        if (state.shuffleEnabled) {
                            Spacer(Modifier.height(2.dp))
                            Box(Modifier.size(3.dp).clip(CircleShape).background(tokens.statusLive))
                        }
                    }
                }
                IconButton(onClick = onPrev, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.SkipPrevious, "Previous", tint = Color.White, modifier = Modifier.size(24.dp))
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable { onTogglePlay() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Play/Pause",
                        tint = Color.Black,
                        modifier = Modifier.size(26.dp),
                    )
                }
                IconButton(onClick = onNext, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White, modifier = Modifier.size(24.dp))
                }
                IconButton(onClick = onCycleRepeat, modifier = Modifier.size(34.dp)) {
                    val repeatActive = state.repeatMode != RepeatMode.OFF
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = if (state.repeatMode == RepeatMode.ONE) {
                                Icons.Rounded.RepeatOne
                            } else {
                                Icons.Rounded.Repeat
                            },
                            contentDescription = "Repeat",
                            tint = if (repeatActive) Color.White else tokens.textSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                        if (repeatActive) {
                            Spacer(Modifier.height(2.dp))
                            Box(Modifier.size(3.dp).clip(CircleShape).background(tokens.statusLive))
                        }
                    }
                }
                Text(
                    text = formatBarTime(dur),
                    color = tokens.textMuted,
                    fontSize = 11.sp,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    modifier = Modifier.padding(start = 6.dp),
                )
            }

            // Right: Lyrics, Lab, Output device pill, Compact Volume
            Row(
                modifier = Modifier.weight(1.1f),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onOpenFullPlayer, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Lyrics, "Lyrics & Player", tint = tokens.textSecondary, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onOpenAudioLab, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.GraphicEq, "Audio Lab", tint = tokens.textSecondary, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(4.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFF1C1C1E))
                        .border(1.dp, Color(0x14FFFFFF), RoundedCornerShape(50))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(tokens.statusLive),
                    )
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.Rounded.Headphones, null, tint = Color.White, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = state.outputDeviceName,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Icon(Icons.Rounded.VolumeUp, null, tint = tokens.textSecondary, modifier = Modifier.size(16.dp))
                Slider(
                    value = state.volume,
                    onValueChange = onVolume,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.White,
                        inactiveTrackColor = Color(0xFF2C2C2E),
                    ),
                    modifier = Modifier.width(82.dp),
                )
            }
        }
    }
}

private fun formatBarTime(ms: Long): String {
    val s = (ms / 1000L).coerceAtLeast(0L)
    return "%d:%02d".format(s / 60L, s % 60L)
}

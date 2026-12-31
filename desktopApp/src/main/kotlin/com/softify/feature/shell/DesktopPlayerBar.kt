package com.softify.feature.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
        codecLabel != null && codecLabel.contains("FLAC") -> "FLAC"
        codecLabel != null && codecLabel.contains("OPUS") -> "OPUS · 48K"
        codecLabel != null && bitrateKbps > 0 -> "$codecLabel · ${bitrateKbps}K"
        codecLabel != null -> codecLabel
        bitrateKbps > 0 -> "${bitrateKbps}K"
        else -> null
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF0A0A0A)),
    ) {
        // Ultra-sleek 3dp thumbless white progress bar across top edge
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(Color(0xFF262628))
                .pointerInput(dur) {
                    detectTapGestures { offset ->
                        val ratio = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        onSeek((ratio * dur).toLong())
                    }
                }
                .pointerInput(dur) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        val ratio = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        onSeek((ratio * dur).toLong())
                    }
                },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(frac)
                    .height(3.dp)
                    .background(Color.White),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(78.dp)
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Left: Artwork + metadata + outlined codec pill + borderless heart
            Row(
                modifier = Modifier
                    .weight(1.15f)
                    .clickable(enabled = track != null) { onOpenFullPlayer() },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF1C1C1E)),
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
                    Spacer(Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = track?.artist ?: "Pick a track to start listening",
                            color = Color(0xFF8E8E93),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (codecBadge != null) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(50))
                                    .padding(horizontal = 6.dp, vertical = 1.5.dp),
                            ) {
                                Text(
                                    text = codecBadge,
                                    color = Color.White,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.5.sp,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
                if (track != null) {
                    Spacer(Modifier.width(6.dp))
                    IconButton(
                        onClick = onToggleLike,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Like",
                            tint = if (liked) Color(0xFFFF5C77) else Color(0xFF8E8E93),
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }

            // Center: Clean white transport icons + tabular timers
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = formatBarTime(state.positionMs),
                    color = Color(0xFF8E8E93),
                    fontSize = 11.sp,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    modifier = Modifier.padding(end = 6.dp),
                )
                IconButton(onClick = onToggleShuffle, modifier = Modifier.size(34.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = "Shuffle",
                            tint = if (state.shuffleEnabled) Color.White else Color(0xFF8E8E93),
                            modifier = Modifier.size(18.dp),
                        )
                        if (state.shuffleEnabled) {
                            Spacer(Modifier.height(2.dp))
                            Box(Modifier.size(3.dp).clip(CircleShape).background(Color.White))
                        }
                    }
                }
                IconButton(onClick = onPrev, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Previous",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .clickable { onTogglePlay() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Play/Pause",
                        tint = Color.White,
                        modifier = Modifier.size(38.dp),
                    )
                }
                IconButton(onClick = onNext, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp),
                    )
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
                            tint = if (repeatActive) Color.White else Color(0xFF8E8E93),
                            modifier = Modifier.size(18.dp),
                        )
                        if (repeatActive) {
                            Spacer(Modifier.height(2.dp))
                            Box(Modifier.size(3.dp).clip(CircleShape).background(Color.White))
                        }
                    }
                }
                Text(
                    text = formatBarTime(dur),
                    color = Color(0xFF8E8E93),
                    fontSize = 11.sp,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    modifier = Modifier.padding(start = 6.dp),
                )
            }

            // Right: Lyrics, Lab, borderless output device pill, thumbless 5dp white volume capsule
            Row(
                modifier = Modifier.weight(1.15f),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onOpenFullPlayer, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Lyrics, "Lyrics & Player", tint = Color(0xFF8E8E93), modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onOpenAudioLab, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.GraphicEq, "Audio Lab", tint = Color(0xFF8E8E93), modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(6.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFF1A1A1D))
                        .padding(horizontal = 11.dp, vertical = 6.dp),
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
                Spacer(Modifier.width(12.dp))
                Icon(Icons.Rounded.VolumeUp, null, tint = Color(0xFF8E8E93), modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(8.dp))
                ThumblessVolumeCapsule(
                    volume = state.volume,
                    onVolume = onVolume,
                    modifier = Modifier.width(88.dp),
                )
            }
        }
    }
}

@Composable
private fun ThumblessVolumeCapsule(
    volume: Float,
    onVolume: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val clamped = volume.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .height(24.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val ratio = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onVolume(ratio)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val ratio = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onVolume(ratio)
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(50))
                .background(Color(0xFF262628)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .height(5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White),
            )
        }
    }
}

private fun formatBarTime(ms: Long): String {
    val s = (ms / 1000L).coerceAtLeast(0L)
    val mins = s / 60L
    val secs = (s % 60L).toString().padStart(2, '0')
    return "$mins:$secs"
}

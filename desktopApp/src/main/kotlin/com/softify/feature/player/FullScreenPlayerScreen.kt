package com.softify.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.softify.core.design.SoftifyTokens
import com.softify.playback.PlaybackUiState

@Composable
fun FullScreenPlayerScreen(
    state: PlaybackUiState,
    onClose: () -> Unit,
    onOpenAudioLab: () -> Unit,
    onTogglePlay: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onVolume: (Float) -> Unit,
    onToggleLike: () -> Unit,
    onAddToPlaylist: () -> Unit = {},
    onOpenCarMode: () -> Unit = {},
    onOpenScreensaver: () -> Unit = {},
    onOpenArtist: (String) -> Unit = {},
    onOpenAlbum: (String, String) -> Unit = { _, _ -> },
    onQueueJumpTo: (Int) -> Unit = {},
    onQueueReorder: (Int, Int) -> Unit = { _, _ -> },
    onQueueRemove: (Int) -> Unit = {},
    onQueueShuffleUpcoming: () -> Unit = {},
    onQueueClearUpcoming: () -> Unit = {},
) {
    val tokens = SoftifyTokens.current
    val track = state.currentTrack
    val dur = state.durationMs.coerceAtLeast(1L)
    val liked = track != null && track.id in state.likedIds
    var showQueue by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.background),
    ) {
        if (!track?.coverUrl.isNullOrBlank()) {
            AsyncImage(
                model = track?.coverUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(64.dp)
                    .alpha(0.28f),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0x991A1014), tokens.background.copy(alpha = 0.88f)),
                    ),
                )
                .padding(28.dp),
        ) {
            Row(
                modifier = Modifier.align(Alignment.TopEnd),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                IconButton(onClick = onOpenCarMode) {
                    Icon(Icons.Rounded.DirectionsCar, "Car Mode", tint = tokens.textPrimary)
                }
                IconButton(onClick = onOpenScreensaver) {
                    Icon(Icons.Rounded.NightlightRound, "Screensaver", tint = tokens.textPrimary)
                }
                IconButton(onClick = { showQueue = !showQueue }) {
                    Icon(Icons.Rounded.QueueMusic, "Queue", tint = if (showQueue) tokens.accent else tokens.textPrimary)
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, "Close", tint = tokens.textPrimary)
                }
            }

        Row(
            modifier = Modifier.fillMaxSize().padding(top = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(40.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.78f)
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(22.dp))
                        .background(tokens.surfaceElevated),
                ) {
                    if (!track?.coverUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = track?.coverUrl,
                            contentDescription = track?.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                Spacer(Modifier.height(24.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(0.85f),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = track?.title ?: "",
                            color = Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = track?.artist ?: "",
                            color = tokens.textSecondary,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable(enabled = !track?.artist.isNullOrBlank()) {
                                track?.artist?.let(onOpenArtist)
                            },
                        )
                        if (!track?.album.isNullOrBlank()) {
                            Text(
                                text = track?.album.orEmpty(),
                                color = tokens.textMuted,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.clickable {
                                    onOpenAlbum(track?.album.orEmpty(), track?.artist.orEmpty())
                                },
                            )
                        }
                    }
                    IconButton(onClick = onToggleLike) {
                        Icon(
                            imageVector = if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Like",
                            tint = if (liked) tokens.accent else Color.White,
                        )
                    }
                    IconButton(onClick = onAddToPlaylist) {
                        Icon(Icons.Rounded.PlaylistAdd, "Add to Playlist", tint = Color.White)
                    }
                    IconButton(onClick = onOpenAudioLab) {
                        Icon(Icons.Rounded.GraphicEq, "Audio Lab", tint = Color.White)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Slider(
                    value = (state.positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f),
                    onValueChange = { onSeek((it * dur).toLong()) },
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.White,
                        inactiveTrackColor = tokens.surfaceHighlight,
                    ),
                    modifier = Modifier.fillMaxWidth(0.85f),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(0.85f),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(formatTime(state.positionMs), color = tokens.textSecondary, fontSize = 12.sp)
                    val bitrateKbps = (state.activeStream?.bitrateBps ?: 0) / 1000
                    Text(
                        text = if (bitrateKbps > 0) "${bitrateKbps} kbps · ${state.activeStream?.codec?.uppercase()}" else "",
                        color = tokens.textSecondary,
                        fontSize = 11.sp,
                    )
                    Text("-${formatTime((dur - state.positionMs).coerceAtLeast(0L))}", color = tokens.textSecondary, fontSize = 12.sp)
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onPrev) {
                        Icon(Icons.Rounded.SkipPrevious, "Previous", tint = Color.White, modifier = Modifier.size(34.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .clickable { onTogglePlay() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play/Pause",
                            tint = Color.Black,
                            modifier = Modifier.size(36.dp),
                        )
                    }
                    IconButton(onClick = onNext) {
                        Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White, modifier = Modifier.size(34.dp))
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0x28FFFFFF))
                        .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(50))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    IconButton(onClick = { showQueue = !showQueue }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.QueueMusic, "Queue", tint = if (showQueue) tokens.accent else Color.White, modifier = Modifier.size(19.dp))
                    }
                    IconButton(onClick = onOpenAudioLab, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.GraphicEq, "Audio Lab", tint = Color.White, modifier = Modifier.size(19.dp))
                    }
                    IconButton(onClick = onAddToPlaylist, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.PlaylistAdd, "Playlist", tint = Color.White, modifier = Modifier.size(19.dp))
                    }
                    IconButton(onClick = onOpenCarMode, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Repeat, "Car Mode", tint = Color.White, modifier = Modifier.size(19.dp))
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Rounded.Headphones, null, tint = tokens.textSecondary, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(state.outputDeviceName, color = tokens.textSecondary, fontSize = 12.sp, maxLines = 1)
                }
            }

            Box(modifier = Modifier.weight(1.1f).fillMaxSize()) {
                LyricsCanvas(
                    lyrics = state.lyrics,
                    positionMs = state.positionMs,
                    onSeek = onSeek,
                )
            }
        }
        }
        if (showQueue) {
            QueueSheet(
                queue = state.queue,
                currentIndex = state.currentIndex,
                onJumpTo = onQueueJumpTo,
                onReorder = onQueueReorder,
                onRemove = onQueueRemove,
                onShuffleUpcoming = onQueueShuffleUpcoming,
                onClearUpcoming = onQueueClearUpcoming,
                onClose = { showQueue = false },
                modifier = Modifier.align(Alignment.CenterEnd),
            )
        }
    }
}

private fun formatTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val m = totalSec / 60L
    val s = totalSec % 60L
    return "%02d:%02d".format(m, s)
}

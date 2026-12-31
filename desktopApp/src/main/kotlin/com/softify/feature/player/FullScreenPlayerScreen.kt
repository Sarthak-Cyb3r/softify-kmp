package com.softify.feature.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.softify.core.design.SoftifyTokens
import com.softify.core.model.StreamInfo
import com.softify.playback.PlaybackUiState

private val MochyHeartLiked = Color(0xFFFF5C77)
private val GlassCircleFill = Color(0x26FFFFFF)
private val GlassCircleBorder = Color(0x24FFFFFF)
private val GlassPillFill = Color(0x24FFFFFF)
private val GlassPillBorder = Color(0x22FFFFFF)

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
    val nextIndex = state.currentIndex + 1
    val nextTrack = if (state.currentIndex >= 0) state.queue.getOrNull(nextIndex) else state.queue.firstOrNull()
    val codecBadge = remember(state.activeStream) { formatCodecPill(state.activeStream) }
    var showQueue by remember { mutableStateOf(false) }

    val heartTint by animateColorAsState(
        targetValue = if (liked) MochyHeartLiked else Color.White,
        animationSpec = tween(durationMillis = 180),
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0A0C)),
    ) {
        // Full-bleed blurred artwork backdrop
        if (!track?.coverUrl.isNullOrBlank()) {
            AsyncImage(
                model = track?.coverUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.12f
                        scaleY = 1.12f
                    }
                    .blur(76.dp)
                    .alpha(0.46f),
            )
        }

        // Rich adaptive dark gradient vignette (Mochy Now Playing warmth + OLED legibility)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color(0x881A100D),
                        0.45f to Color(0xA60E0C0C),
                        1f to Color(0xE808080A),
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color(0x18FFFFFF), Color(0x70000000)),
                        radius = 1200f,
                    ),
                )
                .padding(horizontal = 32.dp, vertical = 22.dp),
        ) {
            // Top-right translucent circular chrome controls
            Row(
                modifier = Modifier.align(Alignment.TopEnd),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TranslucentCircleButton(
                    icon = Icons.Rounded.DirectionsCar,
                    contentDescription = "Car Mode",
                    onClick = onOpenCarMode,
                )
                TranslucentCircleButton(
                    icon = Icons.Rounded.NightlightRound,
                    contentDescription = "Screensaver",
                    onClick = onOpenScreensaver,
                )
                TranslucentCircleButton(
                    icon = Icons.Rounded.QueueMusic,
                    contentDescription = "Queue",
                    tint = if (showQueue) tokens.accent else Color.White,
                    active = showQueue,
                    onClick = { showQueue = !showQueue },
                )
                TranslucentCircleButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Close",
                    onClick = onClose,
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 34.dp),
                horizontalArrangement = Arrangement.spacedBy(44.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Left column: Artwork, metadata, codec pill, scrubber, transport & floating pill bar
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.76f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xFF17171A))
                            .border(1.dp, Color(0x1FFFFFFF), RoundedCornerShape(18.dp)),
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

                    Spacer(Modifier.height(22.dp))

                    // Title + inline codec/sample-rate pill + circular translucent action buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(0.86f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = track?.title ?: "",
                                    color = Color.White,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (!codecBadge.isNullOrBlank()) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(Color(0x28FFFFFF))
                                            .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(50))
                                            .padding(horizontal = 8.dp, vertical = 3.dp),
                                    ) {
                                        Text(
                                            text = codecBadge,
                                            color = Color(0xE6FFFFFF),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            letterSpacing = 0.4.sp,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = track?.artist ?: "",
                                color = Color(0xB8FFFFFF),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.clickable(enabled = !track?.artist.isNullOrBlank()) {
                                    track?.artist?.let(onOpenArtist)
                                },
                            )
                            if (!track?.album.isNullOrBlank()) {
                                Text(
                                    text = track?.album.orEmpty(),
                                    color = Color(0x78FFFFFF),
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.clickable {
                                        onOpenAlbum(track?.album.orEmpty(), track?.artist.orEmpty())
                                    },
                                )
                            }
                        }

                        TranslucentCircleButton(
                            icon = if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Like",
                            tint = heartTint,
                            active = liked,
                            onClick = onToggleLike,
                        )
                        TranslucentCircleButton(
                            icon = Icons.Rounded.PlaylistAdd,
                            contentDescription = "Add to playlist",
                            onClick = onAddToPlaylist,
                        )
                        TranslucentCircleButton(
                            icon = Icons.Rounded.GraphicEq,
                            contentDescription = "Audio Lab",
                            onClick = onOpenAudioLab,
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    // Sleek white scrubber with tabular elapsed/remaining timers
                    Slider(
                        value = (state.positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f),
                        onValueChange = { onSeek((it * dur).toLong()) },
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = Color.White,
                            inactiveTrackColor = Color(0x38FFFFFF),
                        ),
                        modifier = Modifier.fillMaxWidth(0.86f),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(0.86f),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = formatTime(state.positionMs),
                            style = TextStyle(
                                color = Color(0xC2FFFFFF),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum",
                            ),
                        )
                        Text(
                            text = "-${formatTime((dur - state.positionMs).coerceAtLeast(0L))}",
                            style = TextStyle(
                                color = Color(0xC2FFFFFF),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum",
                            ),
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    // Bold white Prev / Play-Pause / Next controls
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(26.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onPrev),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipPrevious,
                                contentDescription = "Previous",
                                tint = Color.White,
                                modifier = Modifier.size(38.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .clickable(onClick = onTogglePlay),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = "Play/Pause",
                                tint = Color(0xFF0A0A0C),
                                modifier = Modifier.size(38.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onNext),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = "Next",
                                tint = Color.White,
                                modifier = Modifier.size(38.dp),
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    // Bottom floating translucent pill bar: Queue | Audio Lab | Playlist | Car Mode
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(GlassPillFill)
                            .border(1.dp, GlassPillBorder, RoundedCornerShape(50))
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    ) {
                        PillBarAction(
                            icon = Icons.Rounded.QueueMusic,
                            label = "Queue",
                            active = showQueue,
                            activeColor = tokens.accent,
                            onClick = { showQueue = !showQueue },
                        )
                        PillDivider()
                        PillBarAction(
                            icon = Icons.Rounded.GraphicEq,
                            label = "Audio Lab",
                            onClick = onOpenAudioLab,
                        )
                        PillDivider()
                        PillBarAction(
                            icon = Icons.Rounded.PlaylistAdd,
                            label = "Playlist",
                            onClick = onAddToPlaylist,
                        )
                        PillDivider()
                        PillBarAction(
                            icon = Icons.Rounded.DirectionsCar,
                            label = "Car Mode",
                            onClick = onOpenCarMode,
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    // Exact active output sink name
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0x16FFFFFF))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Headphones,
                            contentDescription = null,
                            tint = Color(0xB8FFFFFF),
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = state.outputDeviceName,
                            color = Color(0xC8FFFFFF),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Right column: Glowing Synced Lyrics + "Next Song: <title>" pill beneath lyrics
                Column(
                    modifier = Modifier
                        .weight(1.1f)
                        .fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    ) {
                        LyricsCanvas(
                            lyrics = state.lyrics,
                            positionMs = state.positionMs,
                            onSeek = onSeek,
                        )
                    }

                    if (nextTrack != null) {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .padding(start = 24.dp, end = 16.dp, bottom = 4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color(0x22FFFFFF))
                                .border(1.dp, Color(0x20FFFFFF), RoundedCornerShape(50))
                                .clickable {
                                    if (state.currentIndex >= 0 && nextIndex < state.queue.size) {
                                        onQueueJumpTo(nextIndex)
                                    } else {
                                        onNext()
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (!nextTrack.coverUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = nextTrack.coverUrl,
                                    contentDescription = nextTrack.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(RoundedCornerShape(5.dp)),
                                )
                            }
                            Text(
                                text = "Next Song:",
                                color = Color(0x99FFFFFF),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                            )
                            Text(
                                text = nextTrack.title,
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = "Play next",
                                tint = Color(0xB8FFFFFF),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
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

@Composable
private fun TranslucentCircleButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color = Color.White,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    val bg = if (active) Color(0x38FFFFFF) else GlassCircleFill
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, GlassCircleBorder, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(19.dp),
        )
    }
}

@Composable
private fun PillBarAction(
    icon: ImageVector,
    label: String,
    active: Boolean = false,
    activeColor: Color = Color.White,
    onClick: () -> Unit,
) {
    val contentTint = if (active) activeColor else Color(0xE6FFFFFF)
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (active) Color(0x28FFFFFF) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentTint,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = label,
            color = contentTint,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
private fun PillDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(16.dp)
            .background(Color(0x26FFFFFF)),
    )
}

private fun formatCodecPill(stream: StreamInfo?): String? {
    if (stream == null) return null
    val codecUpper = stream.codec.trim().uppercase()
    val bitrateKbps = (stream.bitrateBps / 1000).coerceAtLeast(0)
    return when {
        codecUpper.contains("FLAC") -> "FLAC"
        codecUpper.contains("OPUS") -> "OPUS • 48k"
        codecUpper.contains("AAC") || codecUpper.contains("MP4A") -> {
            if (bitrateKbps > 0) "${bitrateKbps}k AAC" else "AAC"
        }
        bitrateKbps > 0 && codecUpper.isNotEmpty() -> "${bitrateKbps}k $codecUpper"
        codecUpper.isNotEmpty() -> codecUpper
        bitrateKbps > 0 -> "${bitrateKbps}k"
        else -> null
    }
}

private fun formatTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val m = totalSec / 60L
    val s = totalSec % 60L
    val secStr = if (s < 10L) "0$s" else "$s"
    return "$m:$secStr"
}

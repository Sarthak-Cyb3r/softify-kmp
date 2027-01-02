package com.softify.feature.shell

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.softify.core.design.SoftifyTokens
import com.softify.core.model.RepeatMode
import com.softify.playback.PlaybackUiState

private val PlayerDockBackdrop = Color(0xFF000000)
private val PlayerCapsuleFill = Color(0xE6101014)
private val PlayerCapsuleGlassFill = Color(0xCC101014)
private val PlayerCapsuleRim = Color(0x18FFFFFF)
private val PlayerDevicePillBg = Color(0xFF1B1B20)
private val PlayerTrackBg = Color(0xFF2B2B34)
private val LikedHeartColor = Color(0xFFFF5C77)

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
    val capsuleFill = if (tokens.isGlass) PlayerCapsuleGlassFill else PlayerCapsuleFill
    val capsuleShape = RoundedCornerShape(22.dp)
    val track = state.currentTrack
    val dur = state.durationMs.coerceAtLeast(1L)
    val frac = (state.positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
    val liked = track != null && track.id in state.likedIds
    val codecLabel = state.activeStream?.codec?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }
    val codecBadge = when {
        codecLabel != null && codecLabel.contains("FLAC") -> "FLAC"
        codecLabel != null && codecLabel.contains("OPUS") -> "OPUS"
        codecLabel != null && (codecLabel.contains("AAC") || codecLabel.contains("MP4A")) -> "AAC"
        codecLabel != null -> codecLabel.take(6)
        else -> null
    }
    var lastNonZeroVolume by remember { mutableFloatStateOf(0.8f) }
    androidx.compose.runtime.LaunchedEffect(state.volume) {
        if (state.volume > 0.02f) {
            lastNonZeroVolume = state.volume
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(PlayerDockBackdrop)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(74.dp)
                .shadow(
                    elevation = 24.dp,
                    shape = capsuleShape,
                    ambientColor = Color(0xCC000000),
                    spotColor = Color(0xCC000000),
                )
                .clip(capsuleShape)
                .background(capsuleFill)
                .border(width = 1.dp, color = PlayerCapsuleRim, shape = capsuleShape)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Left zone (1f): Cover art + metadata + codec pill + heart
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable(enabled = track != null) { onOpenFullPlayer() },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(tokens.card),
                    contentAlignment = Alignment.Center,
                ) {
                    val coverUrl = track?.coverUrl?.takeIf { it.isNotBlank() }
                    if (coverUrl != null) {
                        AsyncImage(
                            model = com.softify.data.artwork.SpotifyArtworkUrls.toThumbnailUrl(coverUrl),
                            contentDescription = track?.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(48.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = tokens.textMuted,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Text(
                        text = track?.title ?: "Nothing playing",
                        color = tokens.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(3.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Text(
                            text = track?.artist ?: "Pick a track to start",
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
                                    .background(tokens.surfaceElevated)
                                    .padding(horizontal = 6.dp, vertical = 1.5.dp),
                            ) {
                                Text(
                                    text = codecBadge,
                                    color = tokens.textSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.4.sp,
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
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector = if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Like",
                            tint = if (liked) LikedHeartColor else tokens.textSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            // Center zone (1.35f): Transport controls + thumbless rounded scrubber
            Column(
                modifier = Modifier.weight(1.35f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onToggleShuffle, modifier = Modifier.size(30.dp)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = "Shuffle",
                                tint = if (state.shuffleEnabled) tokens.textPrimary else tokens.textMuted,
                                modifier = Modifier.size(16.dp),
                            )
                            if (state.shuffleEnabled) {
                                Spacer(Modifier.height(2.dp))
                                Box(Modifier.size(3.dp).clip(CircleShape).background(tokens.textPrimary))
                            }
                        }
                    }

                    IconButton(onClick = onPrev, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = "Previous",
                            tint = tokens.textPrimary,
                            modifier = Modifier.size(22.dp),
                        )
                    }

                    val playInteraction = remember { MutableInteractionSource() }
                    val playHovered by playInteraction.collectIsHoveredAsState()
                    val playScale by animateFloatAsState(
                        targetValue = if (playHovered) 1.08f else 1.0f,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioMediumBouncy),
                    )
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .graphicsLayer {
                                scaleX = playScale
                                scaleY = playScale
                            }
                            .clip(CircleShape)
                            .background(if (playHovered) Color.White else tokens.textPrimary)
                            .hoverable(playInteraction)
                            .clickable { onTogglePlay() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play/Pause",
                            tint = tokens.background,
                            modifier = Modifier.size(22.dp),
                        )
                    }

                    IconButton(onClick = onNext, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Next",
                            tint = tokens.textPrimary,
                            modifier = Modifier.size(22.dp),
                        )
                    }

                    IconButton(onClick = onCycleRepeat, modifier = Modifier.size(30.dp)) {
                        val repeatActive = state.repeatMode != RepeatMode.OFF
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = if (state.repeatMode == RepeatMode.ONE) {
                                    Icons.Rounded.RepeatOne
                                } else {
                                    Icons.Rounded.Repeat
                                },
                                contentDescription = "Repeat",
                                tint = if (repeatActive) tokens.textPrimary else tokens.textMuted,
                                modifier = Modifier.size(16.dp),
                            )
                            if (repeatActive) {
                                Spacer(Modifier.height(2.dp))
                                Box(Modifier.size(3.dp).clip(CircleShape).background(tokens.textPrimary))
                            }
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = formatBarTime(state.positionMs),
                        color = tokens.textSecondary,
                        fontSize = 11.sp,
                        textAlign = TextAlign.End,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        modifier = Modifier.widthIn(min = 34.dp),
                    )
                    ThumblessProgressScrubber(
                        fraction = frac,
                        durationMs = dur,
                        fillColor = tokens.textPrimary,
                        onSeek = onSeek,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = formatBarTime(dur),
                        color = tokens.textSecondary,
                        fontSize = 11.sp,
                        textAlign = TextAlign.Start,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        modifier = Modifier.widthIn(min = 34.dp),
                    )
                }
            }

            // Right zone (0.95f): Output device pill + Audio Lab + volume capsule
            Row(
                modifier = Modifier.weight(0.95f),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .widthIn(max = 156.dp)
                        .height(28.dp)
                        .clip(RoundedCornerShape(50))
                        .background(PlayerDevicePillBg)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(tokens.statusLive),
                    )
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.Headphones,
                        contentDescription = null,
                        tint = tokens.textSecondary,
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = state.outputDeviceName,
                        color = tokens.textPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(Modifier.width(6.dp))

                IconButton(onClick = onOpenAudioLab, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = "Audio Lab",
                        tint = tokens.textSecondary,
                        modifier = Modifier.size(17.dp),
                    )
                }

                Spacer(Modifier.width(2.dp))

                val volumeIcon = when {
                    state.volume <= 0.01f -> Icons.Rounded.VolumeOff
                    state.volume < 0.5f -> Icons.Rounded.VolumeDown
                    else -> Icons.Rounded.VolumeUp
                }
                IconButton(
                    onClick = {
                        if (state.volume <= 0.01f) {
                            onVolume(lastNonZeroVolume)
                        } else {
                            onVolume(0f)
                        }
                    },
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(
                        imageVector = volumeIcon,
                        contentDescription = "Volume",
                        tint = tokens.textSecondary,
                        modifier = Modifier.size(17.dp),
                    )
                }

                Spacer(Modifier.width(4.dp))

                ThumblessVolumeCapsule(
                    volume = state.volume,
                    fillColor = tokens.textPrimary,
                    onVolume = onVolume,
                    modifier = Modifier.width(88.dp),
                )
            }
        }
    }
}

@Composable
private fun ThumblessProgressScrubber(
    fraction: Float,
    durationMs: Long,
    fillColor: Color,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentDuration by rememberUpdatedState(durationMs)
    val currentOnSeek by rememberUpdatedState(onSeek)
    val clamped = fraction.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .height(16.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val ratio = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    currentOnSeek((ratio * currentDuration).toLong())
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val ratio = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    currentOnSeek((ratio * currentDuration).toLong())
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(50))
                .background(PlayerTrackBg),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .height(4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(fillColor),
            )
        }
    }
}

@Composable
private fun ThumblessVolumeCapsule(
    volume: Float,
    fillColor: Color,
    onVolume: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnVolume by rememberUpdatedState(onVolume)
    val clamped = volume.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .height(22.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val ratio = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    currentOnVolume(ratio)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val ratio = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    currentOnVolume(ratio)
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(50))
                .background(PlayerTrackBg),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .height(4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(fillColor),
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

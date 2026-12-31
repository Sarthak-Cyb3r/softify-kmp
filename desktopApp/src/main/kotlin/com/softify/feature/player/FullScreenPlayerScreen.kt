package com.softify.feature.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.softify.core.design.SoftifyTokens
import com.softify.core.model.StreamInfo
import com.softify.playback.PlaybackUiState

private val MochyWarmTop = Color(0xFF6E3422)
private val MochyWarmDeep = Color(0xFF3A1A11)
private val MochyHeartLiked = Color(0xFFFF5C77)
private val FrostedCircleFill = Color(0x28FFFFFF)
private val CodecBorderHairline = Color(0x55FFFFFF)
private val ScrubberUnfilled = Color(0x38FFFFFF)
private val BottomBarFill = Color(0x14FFFFFF)
private val BottomBarBorder = Color(0x1EFFFFFF)

@Suppress("UNUSED_PARAMETER")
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
    var showActionsMenu by remember { mutableStateOf(false) }

    val heartTint by animateColorAsState(
        targetValue = if (liked) MochyHeartLiked else Color.White,
        animationSpec = tween(durationMillis = 180),
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to MochyWarmTop,
                    1f to MochyWarmDeep,
                ),
            ),
    ) {
        // Full-bleed blurred cover wash across the entire screen
        if (!track?.coverUrl.isNullOrBlank()) {
            AsyncImage(
                model = track?.coverUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.24f
                        scaleY = 1.24f
                    }
                    .blur(84.dp)
                    .alpha(0.54f),
            )
        }

        // Warm cover-derived vertical atmosphere wash (matches Mochy player & lyrics warmth)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.00f to Color(0x5252432F),
                        0.38f to Color(0x9A6E3422),
                        0.72f to Color(0xC86B2B17),
                        1.00f to Color(0xE83A1A11),
                    ),
                ),
        )

        Row(modifier = Modifier.fillMaxSize()) {
            // Left column: Seamless edge-to-edge full-bleed artwork dissolving into warm cover wash
            Box(
                modifier = Modifier
                    .weight(0.94f)
                    .fillMaxHeight(),
            ) {
                if (!track?.coverUrl.isNullOrBlank()) {
                    // Upper crisp edge-to-edge cover art (no box, no margin, no border)
                    AsyncImage(
                        model = track?.coverUrl,
                        contentDescription = track?.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(0.72f)
                            .align(Alignment.TopCenter),
                    )
                    // Soft blurred bottom bleed continuation
                    AsyncImage(
                        model = track?.coverUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(0.52f)
                            .align(Alignment.BottomCenter)
                            .graphicsLayer {
                                scaleX = 1.18f
                                scaleY = 1.18f
                            }
                            .blur(60.dp)
                            .alpha(0.36f),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0f to MochyWarmTop,
                                    1f to MochyWarmDeep,
                                ),
                            ),
                    )
                }

                // Multi-stop vertical gradient scrim dissolving artwork seamlessly into warm wash
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.00f to Color(0x2E000000),
                                0.34f to Color(0x00000000),
                                0.48f to Color(0x4C8C7E76),
                                0.58f to Color(0xBF806A60),
                                0.72f to Color(0xDC6E3422),
                                0.88f to Color(0xEC4E2316),
                                1.00f to Color(0xF63A1A11),
                            ),
                        ),
                )

                // Soft right-edge dissolve so left cover merges invisibly into lyrics pane
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(88.dp)
                        .align(Alignment.CenterEnd)
                        .background(
                            Brush.horizontalGradient(
                                0f to Color.Transparent,
                                1f to Color(0x7A4B2316),
                            ),
                        ),
                )

                // Subtle top drag/status pill hint matching player.jpg
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 18.dp)
                        .width(86.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color(0x55FFFFFF)),
                )

                // Foreground controls floating seamlessly over the soft gradient fade
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(start = 28.dp, end = 28.dp, bottom = 18.dp),
                ) {
                    // Title + outlined translucent codec badge + two frosted circular buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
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
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (!codecBadge.isNullOrBlank()) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .border(1.dp, CodecBorderHairline, RoundedCornerShape(4.dp))
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    ) {
                                        Text(
                                            text = codecBadge,
                                            color = Color(0xE8FFFFFF),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            letterSpacing = 0.6.sp,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = track?.artist ?: "",
                                color = Color(0xD4FFFFFF),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.clickable(enabled = !track?.artist.isNullOrBlank()) {
                                    track?.artist?.let(onOpenArtist)
                                },
                            )
                        }

                        // Frosted circular Heart button
                        FrostedCircleButton(
                            icon = if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Like",
                            tint = heartTint,
                            onClick = onToggleLike,
                        )

                        // Frosted circular ^ menu button
                        Box {
                            FrostedCircleButton(
                                icon = Icons.Rounded.KeyboardArrowUp,
                                contentDescription = "More actions",
                                tint = Color.White,
                                onClick = { showActionsMenu = true },
                            )
                            DropdownMenu(
                                expanded = showActionsMenu,
                                onDismissRequest = { showActionsMenu = false },
                                modifier = Modifier.background(Color(0xF023120D)),
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Add to playlist", color = Color.White, fontSize = 13.sp) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.PlaylistAdd,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                    onClick = {
                                        showActionsMenu = false
                                        onAddToPlaylist()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Audio Lab", color = Color.White, fontSize = 13.sp) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.GraphicEq,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                    onClick = {
                                        showActionsMenu = false
                                        onOpenAudioLab()
                                    },
                                )
                                if (!track?.album.isNullOrBlank()) {
                                    DropdownMenuItem(
                                        text = { Text("Go to album", color = Color.White, fontSize = 13.sp) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.Album,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        },
                                        onClick = {
                                            showActionsMenu = false
                                            onOpenAlbum(track?.album.orEmpty(), track?.artist.orEmpty())
                                        },
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Car Mode", color = Color.White, fontSize = 13.sp) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.DirectionsCar,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                    onClick = {
                                        showActionsMenu = false
                                        onOpenCarMode()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Screensaver", color = Color.White, fontSize = 13.sp) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.NightlightRound,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                    onClick = {
                                        showActionsMenu = false
                                        onOpenScreensaver()
                                    },
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    // Thumbless 5.dp rounded white scrubber + tabular elapsed/remaining timers
                    MochyThumblessScrubber(
                        progress = (state.positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f),
                        onSeekFraction = { fraction -> onSeek((fraction * dur).toLong()) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = formatTime(state.positionMs),
                            style = TextStyle(
                                color = Color(0xDCFFFFFF),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum",
                            ),
                        )
                        Text(
                            text = formatTime((dur - state.positionMs).coerceAtLeast(0L)),
                            style = TextStyle(
                                color = Color(0xDCFFFFFF),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum",
                            ),
                        )
                    }

                    Spacer(Modifier.height(26.dp))

                    // 3 MASSIVE pure-white solid transport icons (NO white circle behind Play!)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(34.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onPrev),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipPrevious,
                                contentDescription = "Previous",
                                tint = Color.White,
                                modifier = Modifier.size(52.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onTogglePlay),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = "Play/Pause",
                                tint = Color.White,
                                modifier = Modifier.size(58.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onNext),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = "Next",
                                tint = Color.White,
                                modifier = Modifier.size(52.dp),
                            )
                        }
                    }

                    Spacer(Modifier.height(28.dp))

                    // Clean subtle bottom pill bar: • ○ ○ | Queue | Audio Lab | Playlist | Car Mode | sink name
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(BottomBarFill)
                            .border(1.dp, BottomBarBorder, RoundedCornerShape(18.dp))
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        // 3 tiny page dot indicators (• ○ ○)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(end = 6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(Color.White),
                            )
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x4DFFFFFF)),
                            )
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x4DFFFFFF)),
                            )
                        }

                        // Compact subtle actions
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            PillBarAction(
                                icon = Icons.Rounded.QueueMusic,
                                label = "Queue",
                                active = showQueue,
                                activeColor = tokens.accent,
                                onClick = { showQueue = !showQueue },
                            )
                            PillBarAction(
                                icon = Icons.Rounded.GraphicEq,
                                label = "Audio Lab",
                                onClick = onOpenAudioLab,
                            )
                            PillBarAction(
                                icon = Icons.Rounded.PlaylistAdd,
                                label = "Playlist",
                                onClick = onAddToPlaylist,
                            )
                            PillBarAction(
                                icon = Icons.Rounded.DirectionsCar,
                                label = "Car Mode",
                                onClick = onOpenCarMode,
                            )
                        }

                        // Exact output sink name (e.g. Rockerz 421)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .padding(start = 6.dp)
                                .weight(1f, fill = false),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Headphones,
                                contentDescription = null,
                                tint = Color(0xC2FFFFFF),
                                modifier = Modifier.size(13.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = state.outputDeviceName,
                                color = Color(0xCCFFFFFF),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // Right column: Clean warm synced lyrics canvas + subtle chrome controls
            Column(
                modifier = Modifier
                    .weight(1.06f)
                    .fillMaxHeight()
                    .padding(top = 16.dp, bottom = 18.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FrostedCircleButton(
                            icon = Icons.Rounded.DirectionsCar,
                            contentDescription = "Car Mode",
                            sizeDp = 34,
                            iconSizeDp = 17,
                            onClick = onOpenCarMode,
                        )
                        FrostedCircleButton(
                            icon = Icons.Rounded.NightlightRound,
                            contentDescription = "Screensaver",
                            sizeDp = 34,
                            iconSizeDp = 17,
                            onClick = onOpenScreensaver,
                        )
                        FrostedCircleButton(
                            icon = Icons.Rounded.QueueMusic,
                            contentDescription = "Queue",
                            tint = if (showQueue) tokens.accent else Color.White,
                            sizeDp = 34,
                            iconSizeDp = 17,
                            onClick = { showQueue = !showQueue },
                        )
                        FrostedCircleButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = "Close",
                            sizeDp = 34,
                            iconSizeDp = 18,
                            onClick = onClose,
                        )
                    }
                }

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
                    Row(
                        modifier = Modifier
                            .padding(start = 28.dp, end = 24.dp, top = 6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color(0x1EFFFFFF))
                            .border(1.dp, Color(0x1CFFFFFF), RoundedCornerShape(50))
                            .clickable {
                                if (state.currentIndex >= 0 && nextIndex < state.queue.size) {
                                    onQueueJumpTo(nextIndex)
                                } else {
                                    onNext()
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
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
                            color = Color(0xA6FFFFFF),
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
                            tint = Color(0xC2FFFFFF),
                            modifier = Modifier.size(16.dp),
                        )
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
private fun MochyThumblessScrubber(
    progress: Float,
    onSeekFraction: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val clamped = progress.coerceIn(0f, 1f)
    var isDragging by remember { mutableStateOf(false) }
    var dragProgress by remember { mutableFloatStateOf(clamped) }
    val displayProgress = if (isDragging) dragProgress else clamped
    val barHeight = if (isDragging) 7.dp else 5.dp

    BoxWithConstraints(
        modifier = modifier
            .height(22.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val frac = if (size.width > 0) (offset.x / size.width).coerceIn(0f, 1f) else 0f
                    onSeekFraction(frac)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        dragProgress = if (size.width > 0) (offset.x / size.width).coerceIn(0f, 1f) else 0f
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        dragProgress = if (size.width > 0) {
                            (change.position.x / size.width).coerceIn(0f, 1f)
                        } else {
                            dragProgress
                        }
                    },
                    onDragEnd = {
                        val finalFrac = dragProgress
                        isDragging = false
                        onSeekFraction(finalFrac)
                    },
                    onDragCancel = {
                        isDragging = false
                    },
                )
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        val density = LocalDensity.current
        val trackWidthPx = with(density) { maxWidth.toPx() }
        val activeWidthDp = with(density) { (trackWidthPx * displayProgress).toDp() }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
                .clip(RoundedCornerShape(50))
                .background(ScrubberUnfilled),
        ) {
            Box(
                modifier = Modifier
                    .width(activeWidthDp.coerceAtLeast(if (displayProgress > 0f) barHeight else 0.dp))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .background(Color.White),
            )
        }
    }
}

@Composable
private fun FrostedCircleButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color = Color.White,
    sizeDp: Int = 36,
    iconSizeDp: Int = 18,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(FrostedCircleFill)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSizeDp.dp),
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
    val contentTint = if (active) activeColor else Color(0xE0FFFFFF)
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (active) Color(0x26FFFFFF) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentTint,
            modifier = Modifier.size(14.dp),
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

private fun formatCodecPill(stream: StreamInfo?): String? {
    if (stream == null) return null
    val codecUpper = stream.codec.trim().uppercase()
    val bitrateKbps = (stream.bitrateBps / 1000).coerceAtLeast(0)
    return when {
        codecUpper.contains("FLAC") -> "FLAC"
        codecUpper.contains("OPUS") -> "OPUS · 48.0 KHZ"
        codecUpper.contains("AAC") || codecUpper.contains("MP4A") -> {
            if (bitrateKbps > 0) "${bitrateKbps}K AAC" else "AAC"
        }
        bitrateKbps > 0 && codecUpper.isNotEmpty() -> "${bitrateKbps}K $codecUpper"
        codecUpper.isNotEmpty() -> codecUpper
        bitrateKbps > 0 -> "${bitrateKbps}K"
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

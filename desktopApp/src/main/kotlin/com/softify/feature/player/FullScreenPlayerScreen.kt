package com.softify.feature.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.softify.core.model.StreamInfo
import com.softify.core.model.Track
import com.softify.playback.PlaybackUiState

private val ObsidianBase = Color(0xFF09090B)
private val TextPrimary = Color(0xFFF5F5F7)
private val TextSecondary = Color(0xB8FFFFFF)
private val TextTertiary = Color(0x8AFFFFFF)
private val HeartLiked = Color(0xFFFF5C77)
private val SinkOnlineGreen = Color(0xFF4ADE80)
private val FrostedCircleFill = Color(0x24FFFFFF)
private val FrostedCircleHover = Color(0x36FFFFFF)
private val FrostedPillFill = Color(0x1EFFFFFF)
private val SegmentedActiveFill = Color(0x34FFFFFF)
private val ArtworkRimHairline = Color(0x18FFFFFF)
private val CodecBorderHairline = Color(0x48FFFFFF)
private val ScrubberUnfilled = Color(0x36FFFFFF)
private val MenuSurface = Color(0xF5141418)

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
    val track = state.currentTrack
    val dur = state.durationMs.coerceAtLeast(1L)
    val liked = track != null && track.id in state.likedIds
    val nextIndex = state.currentIndex + 1
    val nextTrack = if (state.currentIndex >= 0) state.queue.getOrNull(nextIndex) else state.queue.firstOrNull()
    val codecBadge = remember(state.activeStream) { formatCodecPill(state.activeStream) }
    var showQueue by remember { mutableStateOf(false) }
    var showActionsMenu by remember { mutableStateOf(false) }

    val heartTint by animateColorAsState(
        targetValue = if (liked) HeartLiked else TextPrimary,
        animationSpec = tween(durationMillis = 180),
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            .background(ObsidianBase),
    ) {
        // One continuous full-bleed ambient blurred background over #09090B
        if (!track?.coverUrl.isNullOrBlank()) {
            AsyncImage(
                model = track?.coverUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.45f
                        scaleY = 1.45f
                    }
                    .blur(96.dp)
                    .alpha(0.72f),
            )
        }

        // Smooth radial studio depth veil
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        0.00f to Color(0x14000000),
                        0.58f to Color(0x4609090B),
                        1.00f to Color(0x8809090B),
                    ),
                ),
        )

        // Smooth vertical obsidian vignette for crystal-clear typography on any cover
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.00f to Color(0x44000000),
                        0.52f to Color(0x99000000),
                        1.00f to Color(0xCC09090B),
                    ),
                ),
        )

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isCompact = maxWidth < 820.dp
            val sidePad = when {
                maxWidth >= 1240.dp -> 48.dp
                maxWidth >= 1000.dp -> 40.dp
                else -> 36.dp
            }
            val maxArtCap = minOf(380.dp, (maxHeight * 0.46f).coerceAtLeast(180.dp))

            if (!isCompact) {
                Row(modifier = Modifier.fillMaxSize()) {
                    // Left column (44%): crisp square artwork, metadata, scrubber, transport, quiet sink row
                    Column(
                        modifier = Modifier
                            .weight(0.44f)
                            .fillMaxHeight()
                            .padding(horizontal = sidePad, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Spacer(Modifier.height(6.dp))

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 420.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            AlbumArtworkCard(
                                coverUrl = track?.coverUrl,
                                title = track?.title,
                                maxSize = maxArtCap,
                            )

                            Spacer(Modifier.height(28.dp))

                            TrackMetadataRow(
                                track = track,
                                codecBadge = codecBadge,
                                liked = liked,
                                heartTint = heartTint,
                                showActionsMenu = showActionsMenu,
                                onShowActionsMenuChange = { showActionsMenu = it },
                                onToggleLike = onToggleLike,
                                onOpenArtist = onOpenArtist,
                                onOpenAlbum = onOpenAlbum,
                                onAddToPlaylist = onAddToPlaylist,
                                onOpenAudioLab = onOpenAudioLab,
                                onOpenCarMode = onOpenCarMode,
                                onOpenScreensaver = onOpenScreensaver,
                            )

                            Spacer(Modifier.height(20.dp))

                            StudioScrubber(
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
                                        color = TextSecondary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        fontFeatureSettings = "tnum",
                                    ),
                                )
                                Text(
                                    text = "-${formatTime((dur - state.positionMs).coerceAtLeast(0L))}",
                                    style = TextStyle(
                                        color = TextTertiary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        fontFeatureSettings = "tnum",
                                    ),
                                )
                            }

                            Spacer(Modifier.height(22.dp))

                            TransportControlsRow(
                                isPlaying = state.isPlaying,
                                onPrev = onPrev,
                                onTogglePlay = onTogglePlay,
                                onNext = onNext,
                                playSize = 64.dp,
                                skipIconSize = 36.dp,
                            )
                        }

                        // Quiet bottom row: output sink pill + Audio Lab + Add to playlist
                        BottomQuietRow(
                            outputDeviceName = state.outputDeviceName,
                            onOpenAudioLab = onOpenAudioLab,
                            onAddToPlaylist = onAddToPlaylist,
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 420.dp),
                        )
                    }

                    // Right column (56%): segmented switcher + action circles + Lyrics/Queue crossfade + Up Next peek
                    Column(
                        modifier = Modifier
                            .weight(0.56f)
                            .fillMaxHeight()
                            .padding(top = 24.dp, bottom = 24.dp),
                    ) {
                        RightColumnTopBar(
                            showQueue = showQueue,
                            onSelectQueue = { showQueue = it },
                            onOpenCarMode = onOpenCarMode,
                            onOpenScreensaver = onOpenScreensaver,
                            onClose = onClose,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 28.dp, end = 32.dp),
                        )

                        Spacer(Modifier.height(10.dp))

                        AnimatedContent(
                            targetState = showQueue,
                            transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                        ) { showingQueue ->
                            if (showingQueue) {
                                QueueSheet(
                                    queue = state.queue,
                                    currentIndex = state.currentIndex,
                                    onJumpTo = onQueueJumpTo,
                                    onReorder = onQueueReorder,
                                    onRemove = onQueueRemove,
                                    onShuffleUpcoming = onQueueShuffleUpcoming,
                                    onClearUpcoming = onQueueClearUpcoming,
                                    onClose = { showQueue = false },
                                    embeddedInPlayer = true,
                                )
                            } else {
                                LyricsCanvas(
                                    lyrics = state.lyrics,
                                    positionMs = state.positionMs,
                                    onSeek = onSeek,
                                )
                            }
                        }

                        if (!showQueue && nextTrack != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 28.dp, end = 32.dp, top = 8.dp),
                                contentAlignment = Alignment.CenterEnd,
                            ) {
                                UpNextPeekPill(
                                    track = nextTrack,
                                    onOpenQueue = { showQueue = true },
                                    onSkipNext = {
                                        if (state.currentIndex >= 0 && nextIndex < state.queue.size) {
                                            onQueueJumpTo(nextIndex)
                                        } else {
                                            onNext()
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            } else {
                // Narrow window graceful adaptation
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    RightColumnTopBar(
                        showQueue = showQueue,
                        onSelectQueue = { showQueue = it },
                        onOpenCarMode = onOpenCarMode,
                        onOpenScreensaver = onOpenScreensaver,
                        onClose = onClose,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    // Compact header artwork + metadata
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .shadow(
                                    elevation = 16.dp,
                                    shape = RoundedCornerShape(14.dp),
                                    ambientColor = Color(0x99000000),
                                    spotColor = Color(0x99000000),
                                )
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF141418))
                                .border(1.dp, ArtworkRimHairline, RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (!track?.coverUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = track?.coverUrl,
                                    contentDescription = track?.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.MusicNote,
                                    contentDescription = null,
                                    tint = TextTertiary,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                        }

                        TrackMetadataRow(
                            track = track,
                            codecBadge = codecBadge,
                            liked = liked,
                            heartTint = heartTint,
                            showActionsMenu = showActionsMenu,
                            onShowActionsMenuChange = { showActionsMenu = it },
                            onToggleLike = onToggleLike,
                            onOpenArtist = onOpenArtist,
                            onOpenAlbum = onOpenAlbum,
                            onAddToPlaylist = onAddToPlaylist,
                            onOpenAudioLab = onOpenAudioLab,
                            onOpenCarMode = onOpenCarMode,
                            onOpenScreensaver = onOpenScreensaver,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    AnimatedContent(
                        targetState = showQueue,
                        transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    ) { showingQueue ->
                        if (showingQueue) {
                            QueueSheet(
                                queue = state.queue,
                                currentIndex = state.currentIndex,
                                onJumpTo = onQueueJumpTo,
                                onReorder = onQueueReorder,
                                onRemove = onQueueRemove,
                                onShuffleUpcoming = onQueueShuffleUpcoming,
                                onClearUpcoming = onQueueClearUpcoming,
                                onClose = { showQueue = false },
                                embeddedInPlayer = true,
                            )
                        } else {
                            LyricsCanvas(
                                lyrics = state.lyrics,
                                positionMs = state.positionMs,
                                onSeek = onSeek,
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        StudioScrubber(
                            progress = (state.positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f),
                            onSeekFraction = { fraction -> onSeek((fraction * dur).toLong()) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = formatTime(state.positionMs),
                                style = TextStyle(
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    fontFeatureSettings = "tnum",
                                ),
                            )
                            Text(
                                text = "-${formatTime((dur - state.positionMs).coerceAtLeast(0L))}",
                                style = TextStyle(
                                    color = TextTertiary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    fontFeatureSettings = "tnum",
                                ),
                            )
                        }
                        TransportControlsRow(
                            isPlaying = state.isPlaying,
                            onPrev = onPrev,
                            onTogglePlay = onTogglePlay,
                            onNext = onNext,
                            playSize = 56.dp,
                            skipIconSize = 32.dp,
                        )
                        BottomQuietRow(
                            outputDeviceName = state.outputDeviceName,
                            onOpenAudioLab = onOpenAudioLab,
                            onAddToPlaylist = onAddToPlaylist,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AlbumArtworkCard(
    coverUrl: String?,
    title: String?,
    maxSize: Dp,
) {
    val artShape = RoundedCornerShape(22.dp)
    Box(
        modifier = Modifier
            .widthIn(max = maxSize)
            .fillMaxWidth()
            .aspectRatio(1f)
            .shadow(
                elevation = 28.dp,
                shape = artShape,
                ambientColor = Color(0xC0000000),
                spotColor = Color(0xC0000000),
            )
            .clip(artShape)
            .background(Color(0xFF141418))
            .border(1.dp, ArtworkRimHairline, artShape),
        contentAlignment = Alignment.Center,
    ) {
        if (!coverUrl.isNullOrBlank()) {
            AsyncImage(
                model = coverUrl,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = Color(0x4DFFFFFF),
                modifier = Modifier.size(64.dp),
            )
        }
    }
}

@Composable
private fun TrackMetadataRow(
    track: Track?,
    codecBadge: String?,
    liked: Boolean,
    heartTint: Color,
    showActionsMenu: Boolean,
    onShowActionsMenuChange: (Boolean) -> Unit,
    onToggleLike: () -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenAlbum: (String, String) -> Unit,
    onAddToPlaylist: () -> Unit,
    onOpenAudioLab: () -> Unit,
    onOpenCarMode: () -> Unit,
    onOpenScreensaver: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = track?.title ?: "",
                    color = TextPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (!codecBadge.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color(0x0EFFFFFF))
                            .border(1.dp, CodecBorderHairline, RoundedCornerShape(5.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = codecBadge,
                            color = Color(0xE0FFFFFF),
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
                color = TextSecondary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable(enabled = !track?.artist.isNullOrBlank()) {
                    track?.artist?.let(onOpenArtist)
                },
            )
        }

        FrostedCircleButton(
            icon = if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            contentDescription = if (liked) "Unlike" else "Like",
            tint = heartTint,
            sizeDp = 36,
            iconSizeDp = 18,
            onClick = onToggleLike,
        )

        Box {
            FrostedCircleButton(
                icon = Icons.Rounded.MoreHoriz,
                contentDescription = "More actions",
                tint = TextPrimary,
                sizeDp = 36,
                iconSizeDp = 18,
                onClick = { onShowActionsMenuChange(true) },
            )
            DropdownMenu(
                expanded = showActionsMenu,
                onDismissRequest = { onShowActionsMenuChange(false) },
                modifier = Modifier.background(MenuSurface),
            ) {
                DropdownMenuItem(
                    text = { Text("Add to playlist", color = TextPrimary, fontSize = 13.sp) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.PlaylistAdd,
                            contentDescription = null,
                            tint = TextPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    onClick = {
                        onShowActionsMenuChange(false)
                        onAddToPlaylist()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Audio Lab", color = TextPrimary, fontSize = 13.sp) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = SinkOnlineGreen,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    onClick = {
                        onShowActionsMenuChange(false)
                        onOpenAudioLab()
                    },
                )
                if (!track?.album.isNullOrBlank()) {
                    DropdownMenuItem(
                        text = { Text("Go to album", color = TextPrimary, fontSize = 13.sp) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Album,
                                contentDescription = null,
                                tint = TextPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        onClick = {
                            onShowActionsMenuChange(false)
                            onOpenAlbum(track?.album.orEmpty(), track?.artist.orEmpty())
                        },
                    )
                }
                DropdownMenuItem(
                    text = { Text("Car Mode", color = TextPrimary, fontSize = 13.sp) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.DirectionsCar,
                            contentDescription = null,
                            tint = TextPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    onClick = {
                        onShowActionsMenuChange(false)
                        onOpenCarMode()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Screensaver", color = TextPrimary, fontSize = 13.sp) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.NightlightRound,
                            contentDescription = null,
                            tint = TextPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    onClick = {
                        onShowActionsMenuChange(false)
                        onOpenScreensaver()
                    },
                )
            }
        }
    }
}

@Composable
private fun TransportControlsRow(
    isPlaying: Boolean,
    onPrev: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    playSize: Dp,
    skipIconSize: Dp,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val prevInteraction = remember { MutableInteractionSource() }
        val prevHovered by prevInteraction.collectIsHoveredAsState()
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .hoverable(prevInteraction)
                .background(if (prevHovered) Color(0x1FFFFFFF) else Color.Transparent)
                .clickable(onClick = onPrev),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipPrevious,
                contentDescription = "Previous",
                tint = TextPrimary,
                modifier = Modifier.size(skipIconSize),
            )
        }

        val playInteraction = remember { MutableInteractionSource() }
        val playHovered by playInteraction.collectIsHoveredAsState()
        val playScale = if (playHovered) 1.04f else 1.0f
        Box(
            modifier = Modifier
                .size(playSize)
                .graphicsLayer {
                    scaleX = playScale
                    scaleY = playScale
                }
                .shadow(
                    elevation = 18.dp,
                    shape = CircleShape,
                    ambientColor = Color(0x66000000),
                    spotColor = Color(0x66000000),
                )
                .clip(CircleShape)
                .hoverable(playInteraction)
                .background(Color.White)
                .clickable(onClick = onTogglePlay),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = ObsidianBase,
                modifier = Modifier.size(playSize * 0.54f),
            )
        }

        val nextInteraction = remember { MutableInteractionSource() }
        val nextHovered by nextInteraction.collectIsHoveredAsState()
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .hoverable(nextInteraction)
                .background(if (nextHovered) Color(0x1FFFFFFF) else Color.Transparent)
                .clickable(onClick = onNext),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = "Next",
                tint = TextPrimary,
                modifier = Modifier.size(skipIconSize),
            )
        }
    }
}

@Composable
private fun BottomQuietRow(
    outputDeviceName: String,
    onOpenAudioLab: () -> Unit,
    onAddToPlaylist: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f, fill = false)
                .clip(RoundedCornerShape(50))
                .background(Color(0x18FFFFFF))
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(SinkOnlineGreen),
            )
            Icon(
                imageVector = Icons.Rounded.Headphones,
                contentDescription = null,
                tint = Color(0xCCFFFFFF),
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = outputDeviceName,
                color = Color(0xD8FFFFFF),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(Modifier.width(12.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FrostedCircleButton(
                icon = Icons.Rounded.GraphicEq,
                contentDescription = "Audio Lab",
                tint = Color(0xE0FFFFFF),
                sizeDp = 32,
                iconSizeDp = 16,
                onClick = onOpenAudioLab,
            )
            FrostedCircleButton(
                icon = Icons.Rounded.PlaylistAdd,
                contentDescription = "Add to playlist",
                tint = Color(0xE0FFFFFF),
                sizeDp = 32,
                iconSizeDp = 16,
                onClick = onAddToPlaylist,
            )
        }
    }
}

@Composable
private fun RightColumnTopBar(
    showQueue: Boolean,
    onSelectQueue: (Boolean) -> Unit,
    onOpenCarMode: () -> Unit,
    onOpenScreensaver: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Sleek borderless segmented switcher
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(FrostedPillFill)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            SegmentedTabButton(
                label = "Lyrics",
                selected = !showQueue,
                onClick = { onSelectQueue(false) },
            )
            SegmentedTabButton(
                label = "Queue",
                selected = showQueue,
                onClick = { onSelectQueue(true) },
            )
        }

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
                icon = Icons.Rounded.Close,
                contentDescription = "Close",
                sizeDp = 34,
                iconSizeDp = 18,
                onClick = onClose,
            )
        }
    }
}

@Composable
private fun SegmentedTabButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) SegmentedActiveFill else Color.Transparent,
        animationSpec = tween(160),
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) Color.White else Color(0xA6FFFFFF),
        animationSpec = tween(160),
    )
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
private fun UpNextPeekPill(
    track: Track,
    onOpenQueue: () -> Unit,
    onSkipNext: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val pillBg by animateColorAsState(
        targetValue = if (hovered) Color(0x28FFFFFF) else Color(0x18FFFFFF),
        animationSpec = tween(140),
    )
    Row(
        modifier = Modifier
            .widthIn(max = 360.dp)
            .clip(RoundedCornerShape(50))
            .hoverable(interactionSource)
            .background(pillBg)
            .clickable(onClick = onOpenQueue)
            .padding(start = 8.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (!track.coverUrl.isNullOrBlank()) {
            AsyncImage(
                model = track.coverUrl,
                contentDescription = track.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(6.dp)),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0x22FFFFFF)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
        Text(
            text = "Up Next",
            color = Color(0x99FFFFFF),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
        Text(
            text = track.title,
            color = TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(Color(0x1EFFFFFF))
                .clickable(onClick = onSkipNext),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = "Play next",
                tint = TextPrimary,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Composable
private fun StudioScrubber(
    progress: Float,
    onSeekFraction: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val clamped = progress.coerceIn(0f, 1f)
    var isDragging by remember { mutableStateOf(false) }
    var dragProgress by remember { mutableFloatStateOf(clamped) }
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val displayProgress = if (isDragging) dragProgress else clamped
    val barHeight by animateDpAsState(
        targetValue = if (isDragging || isHovered) 7.dp else 5.dp,
        animationSpec = tween(120),
    )

    BoxWithConstraints(
        modifier = modifier
            .height(22.dp)
            .hoverable(interactionSource)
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
    tint: Color = TextPrimary,
    sizeDp: Int = 36,
    iconSizeDp: Int = 18,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val bg by animateColorAsState(
        targetValue = if (hovered) FrostedCircleHover else FrostedCircleFill,
        animationSpec = tween(140),
    )
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .hoverable(interactionSource)
            .background(bg)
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

private fun formatCodecPill(stream: StreamInfo?): String? {
    if (stream == null) return null
    val codecUpper = stream.codec.trim().uppercase()
    val bitrateKbps = (stream.bitrateBps / 1000).coerceAtLeast(0)
    return when {
        codecUpper.contains("FLAC") -> "FLAC"
        codecUpper.contains("OPUS") -> "OPUS"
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

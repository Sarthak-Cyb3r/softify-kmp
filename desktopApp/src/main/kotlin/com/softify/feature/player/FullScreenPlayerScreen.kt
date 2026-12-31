package com.softify.feature.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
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

private val ObsidianBase = Color(0xFF000000)
private val TextPrimary = Color(0xFFFFFFFF)
private val TextSecondary = Color(0xCCFFFFFF)
private val HeartLiked = Color(0xFFFF5C77)
private val SinkOnlineGreen = Color(0xFF4ADE80)
private val FrostedCircleFill = Color(0x2EFFFFFF)
private val FrostedCircleHover = Color(0x42FFFFFF)
private val FrostedCircleBorder = Color(0x26FFFFFF)
private val FrostedPillFill = Color(0x26FFFFFF)
private val SegmentedActiveFill = Color(0x42FFFFFF)
private val ArtworkRimHairline = Color(0x28FFFFFF)
private val CodecBorderHairline = Color(0x72FFFFFF)
private val CodecFill = Color(0x18FFFFFF)
private val ScrubberUnfilled = Color(0x42FFFFFF)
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
        // Vibrant saturated full-bleed album-tinted backdrop
        if (!track?.coverUrl.isNullOrBlank()) {
            AsyncImage(
                model = track?.coverUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.42f
                        scaleY = 1.42f
                    }
                    .blur(64.dp)
                    .alpha(0.92f),
            )
        }

        // Light edge framing vignette preserving saturated warm hues
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        0.00f to Color.Transparent,
                        0.68f to Color(0x10000000),
                        1.00f to Color(0x3E09090B),
                    ),
                ),
        )

        // Saturated vertical tint gradient fading gently without killing album colors
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.00f to Color(0x18000000),
                        0.48f to Color(0x3209090B),
                        1.00f to Color(0x8A09090B),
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
            val maxArtCap = minOf(400.dp, (maxHeight * 0.50f).coerceAtLeast(200.dp))

            if (!isCompact) {
                Row(modifier = Modifier.fillMaxSize()) {
                    // Left column (44%): crisp feathered artwork, metadata, scrubber, Mochy transport, quiet sink row
                    Column(
                        modifier = Modifier
                            .weight(0.44f)
                            .fillMaxHeight()
                            .padding(horizontal = sidePad, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Spacer(Modifier.height(4.dp))

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 440.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            AlbumArtworkCard(
                                coverUrl = track?.coverUrl,
                                title = track?.title,
                                maxSize = maxArtCap,
                            )

                            Spacer(Modifier.height(18.dp))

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

                            Spacer(Modifier.height(18.dp))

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
                                        color = Color(0xE8FFFFFF),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        fontFeatureSettings = "tnum",
                                    ),
                                )
                                Text(
                                    text = "-${formatTime((dur - state.positionMs).coerceAtLeast(0L))}",
                                    style = TextStyle(
                                        color = Color(0xCCFFFFFF),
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
                                playIconSize = 68.dp,
                                skipIconSize = 48.dp,
                            )
                        }

                        // Quiet bottom row: output sink pill + Audio Lab + Add to playlist
                        BottomQuietRow(
                            outputDeviceName = state.outputDeviceName,
                            onOpenAudioLab = onOpenAudioLab,
                            onAddToPlaylist = onAddToPlaylist,
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 440.dp),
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

                        Spacer(Modifier.height(8.dp))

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
                // Compact window: full-width edge-softened hero artwork melting into the tinted backdrop
                val heroHeight = (maxHeight * 0.28f).coerceIn(136.dp, 224.dp)
                Box(modifier = Modifier.fillMaxSize()) {
                    if (!track?.coverUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = track?.coverUrl,
                            contentDescription = track?.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(heroHeight)
                                .align(Alignment.TopCenter)
                                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                                .drawWithContent {
                                    drawContent()
                                    drawRect(
                                        brush = Brush.verticalGradient(
                                            0.00f to Color.Black,
                                            0.54f to Color.Black,
                                            1.00f to Color.Transparent,
                                        ),
                                        blendMode = BlendMode.DstIn,
                                    )
                                },
                        )
                        // Subtle top scrim so switcher & close circles stay crisp over bright skies
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(82.dp)
                                .align(Alignment.TopCenter)
                                .background(
                                    Brush.verticalGradient(
                                        0.00f to Color(0x52000000),
                                        1.00f to Color.Transparent,
                                    ),
                                ),
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 18.dp),
                    ) {
                        RightColumnTopBar(
                            showQueue = showQueue,
                            onSelectQueue = { showQueue = it },
                            onOpenCarMode = onOpenCarMode,
                            onOpenScreensaver = onOpenScreensaver,
                            onClose = onClose,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 16.dp),
                        )

                        Spacer(Modifier.height((heroHeight - 108.dp).coerceAtLeast(16.dp)))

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
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 22.dp),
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

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 22.dp, vertical = 6.dp),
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
                                        color = Color(0xE8FFFFFF),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        fontFeatureSettings = "tnum",
                                    ),
                                )
                                Text(
                                    text = "-${formatTime((dur - state.positionMs).coerceAtLeast(0L))}",
                                    style = TextStyle(
                                        color = Color(0xCCFFFFFF),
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
                                playIconSize = 56.dp,
                                skipIconSize = 40.dp,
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
}

@Composable
private fun AlbumArtworkCard(
    coverUrl: String?,
    title: String?,
    maxSize: Dp,
) {
    val artShape = RoundedCornerShape(24.dp)
    Box(
        modifier = Modifier
            .widthIn(max = maxSize)
            .fillMaxWidth()
            .aspectRatio(1f)
            .shadow(
                elevation = 32.dp,
                shape = artShape,
                ambientColor = Color(0x70000000),
                spotColor = Color(0x80000000),
            )
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .drawWithContent {
                drawContent()
                drawRect(
                    brush = Brush.verticalGradient(
                        0.00f to Color.Black,
                        0.76f to Color.Black,
                        1.00f to Color.Transparent,
                    ),
                    blendMode = BlendMode.DstIn,
                )
            }
            .clip(artShape)
            .background(Color(0x28141418))
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    0.00f to ArtworkRimHairline,
                    0.70f to Color(0x14FFFFFF),
                    1.00f to Color.Transparent,
                ),
                shape = artShape,
            ),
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
                tint = Color(0x66FFFFFF),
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
                            .background(CodecFill)
                            .border(1.dp, CodecBorderHairline, RoundedCornerShape(5.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = codecBadge,
                            color = Color(0xF0FFFFFF),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.5.sp,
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
    playIconSize: Dp,
    skipIconSize: Dp,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(32.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TransportGlyphButton(
            icon = Icons.Rounded.SkipPrevious,
            contentDescription = "Previous",
            iconSize = skipIconSize,
            hitSize = skipIconSize + 18.dp,
            hoverScale = 1.05f,
            onClick = onPrev,
        )

        TransportGlyphButton(
            icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            contentDescription = if (isPlaying) "Pause" else "Play",
            iconSize = playIconSize,
            hitSize = playIconSize + 16.dp,
            hoverScale = 1.07f,
            onClick = onTogglePlay,
        )

        TransportGlyphButton(
            icon = Icons.Rounded.SkipNext,
            contentDescription = "Next",
            iconSize = skipIconSize,
            hitSize = skipIconSize + 18.dp,
            hoverScale = 1.05f,
            onClick = onNext,
        )
    }
}

@Composable
private fun TransportGlyphButton(
    icon: ImageVector,
    contentDescription: String,
    iconSize: Dp,
    hitSize: Dp,
    hoverScale: Float,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val scale by animateFloatAsState(
        targetValue = if (hovered) hoverScale else 1.0f,
        animationSpec = tween(140),
    )
    val bgColor by animateColorAsState(
        targetValue = if (hovered) Color(0x1EFFFFFF) else Color.Transparent,
        animationSpec = tween(140),
    )
    Box(
        modifier = Modifier
            .size(hitSize)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .hoverable(interactionSource)
            .background(bgColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(iconSize),
        )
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
                .background(Color(0x20FFFFFF))
                .border(1.dp, Color(0x18FFFFFF), RoundedCornerShape(50))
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
        targetValue = if (hovered) Color(0x34FFFFFF) else Color(0x22FFFFFF),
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
        val thumbSize by animateDpAsState(
            targetValue = if (isDragging || isHovered) 13.dp else 10.dp,
            animationSpec = tween(120),
        )
        val thumbSizePx = with(density) { thumbSize.toPx() }
        val activeWidthDp = with(density) { (trackWidthPx * displayProgress).toDp() }
        val thumbOffsetDp = with(density) {
            ((trackWidthPx - thumbSizePx).coerceAtLeast(0f) * displayProgress).toDp()
        }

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

        Box(
            modifier = Modifier
                .padding(start = thumbOffsetDp)
                .size(thumbSize)
                .shadow(
                    elevation = 6.dp,
                    shape = CircleShape,
                    ambientColor = Color(0x55000000),
                    spotColor = Color(0x55000000),
                )
                .clip(CircleShape)
                .background(Color.White),
        )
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
            .border(1.dp, FrostedCircleBorder, CircleShape)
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
        codecUpper.contains("OPUS") -> "OPUS · 48.0 KHz"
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

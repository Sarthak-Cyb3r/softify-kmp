package com.softify.feature.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.softify.core.design.SoftifyTokens
import com.softify.core.model.Track

private val QueuePanelBg = Color(0xFF0C0C0F)
private val QueueDividerHairline = Color(0x12FFFFFF)
private val QueueCardBg = Color(0xFF141418)
private val QueueCardHoverBg = Color(0xFF1C1C22)
private val QueuePillBg = Color(0xFF1D1D24)
private val QueuePillHoverBg = Color(0xFF282832)

private val GlassNowPlaying = Color(0x18FFFFFF)
private val GlassTrack = Color(0x10FFFFFF)
private val GlassTrackHover = Color(0x1AFFFFFF)
private val GlassPill = Color(0x18FFFFFF)
private val GlassPillHover = Color(0x26FFFFFF)

private val StandalonePrimary = Color(0xFFF5F5F7)
private val StandaloneSecondary = Color(0xFFA1A1AA)
private val StandaloneMuted = Color(0xFF71717A)

@Composable
fun QueueSheet(
    queue: List<Track>,
    currentIndex: Int,
    onJumpTo: (Int) -> Unit,
    onReorder: (Int, Int) -> Unit,
    onRemove: (Int) -> Unit,
    onShuffleUpcoming: () -> Unit,
    onClearUpcoming: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    embeddedInPlayer: Boolean = false,
) {
    val tokens = SoftifyTokens.current
    val hasValidCurrent = currentIndex in queue.indices
    val currentTrack = if (hasValidCurrent) queue[currentIndex] else null

    val earlierEntries = remember(queue, currentIndex) {
        if (hasValidCurrent && currentIndex > 0) {
            queue.subList(0, currentIndex).mapIndexed { idx, track -> idx to track }
        } else {
            emptyList()
        }
    }
    val upcomingEntries = remember(queue, currentIndex) {
        if (hasValidCurrent) {
            queue.subList(currentIndex + 1, queue.size)
                .mapIndexed { offset, track -> (currentIndex + 1 + offset) to track }
        } else {
            queue.mapIndexed { idx, track -> idx to track }
        }
    }
    val minReorderIdx = if (hasValidCurrent) currentIndex + 1 else 0
    var showEarlier by remember { mutableStateOf(false) }

    val primaryColor = if (embeddedInPlayer) Color(0xFFF5F5F7) else StandalonePrimary
    val secondaryColor = if (embeddedInPlayer) Color(0xC2FFFFFF) else StandaloneSecondary
    val mutedColor = if (embeddedInPlayer) Color(0x88FFFFFF) else StandaloneMuted

    Column(
        modifier = modifier
            .fillMaxHeight()
            .then(if (embeddedInPlayer) Modifier.fillMaxWidth() else Modifier.width(368.dp))
            .background(if (embeddedInPlayer) Color.Transparent else QueuePanelBg)
            .then(
                if (embeddedInPlayer) {
                    Modifier
                } else {
                    Modifier.drawBehind {
                        val stroke = 1.dp.toPx()
                        drawLine(
                            color = QueueDividerHairline,
                            start = Offset(stroke / 2f, 0f),
                            end = Offset(stroke / 2f, size.height),
                            strokeWidth = stroke,
                        )
                    }
                },
            )
            .padding(
                start = if (embeddedInPlayer) 28.dp else 18.dp,
                end = if (embeddedInPlayer) 32.dp else 18.dp,
                top = if (embeddedInPlayer) 10.dp else 20.dp,
                bottom = if (embeddedInPlayer) 8.dp else 20.dp,
            ),
    ) {
        // Standalone header only (hidden when embedded in FullScreenPlayerScreen)
        if (!embeddedInPlayer) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Queue",
                        color = primaryColor,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    val countSummary = when {
                        queue.isEmpty() -> "No tracks queued"
                        hasValidCurrent -> {
                            val upCount = upcomingEntries.size
                            val upWord = if (upCount == 1) "track" else "tracks"
                            "$upCount $upWord up next · ${queue.size} total"
                        }
                        else -> {
                            val word = if (queue.size == 1) "track" else "tracks"
                            "${queue.size} $word"
                        }
                    }
                    Text(
                        text = countSummary,
                        color = secondaryColor,
                        fontSize = 12.sp,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(QueuePillBg)
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close Queue",
                        tint = primaryColor,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
        } else {
            Spacer(Modifier.height(8.dp))
        }

        // Now Playing section
        if (currentTrack != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.padding(bottom = 10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(tokens.accent),
                )
                Text(
                    text = "NOW PLAYING",
                    color = secondaryColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.9.sp,
                )
            }
            NowPlayingCard(
                track = currentTrack,
                accentColor = tokens.accent,
                primaryColor = primaryColor,
                secondaryColor = secondaryColor,
                mutedColor = mutedColor,
                embeddedInPlayer = embeddedInPlayer,
                onClick = { onJumpTo(currentIndex) },
            )
            Spacer(Modifier.height(22.dp))
        }

        // Up Next header + count badge + Shuffle/Clear frosted pills
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Up Next",
                    color = primaryColor,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (embeddedInPlayer) GlassPill else QueuePillBg)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = "${upcomingEntries.size}",
                        color = secondaryColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ActionPill(
                    label = "Shuffle",
                    icon = Icons.Rounded.Shuffle,
                    enabled = upcomingEntries.size >= 2,
                    tint = primaryColor,
                    embeddedInPlayer = embeddedInPlayer,
                    onClick = onShuffleUpcoming,
                )
                ActionPill(
                    label = "Clear",
                    icon = Icons.Rounded.DeleteOutline,
                    enabled = upcomingEntries.isNotEmpty(),
                    tint = secondaryColor,
                    embeddedInPlayer = embeddedInPlayer,
                    onClick = onClearUpcoming,
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // Upcoming list / Empty state
        AnimatedContent(
            targetState = upcomingEntries.isEmpty() && earlierEntries.isEmpty(),
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) { isCompletelyEmpty ->
            if (isCompletelyEmpty) {
                EmptyQueueState(
                    hasCurrent = currentTrack != null,
                    primaryColor = primaryColor,
                    secondaryColor = secondaryColor,
                    mutedColor = mutedColor,
                    embeddedInPlayer = embeddedInPlayer,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                        .drawWithContent {
                            drawContent()
                            drawRect(
                                brush = Brush.verticalGradient(
                                    0.00f to Color.Black,
                                    0.86f to Color.Black,
                                    1.00f to Color.Transparent,
                                ),
                                blendMode = BlendMode.DstIn,
                            )
                        },
                    contentPadding = PaddingValues(bottom = 36.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (upcomingEntries.isEmpty()) {
                        item(key = "empty_up_next") {
                            EmptyQueueState(
                                hasCurrent = currentTrack != null,
                                primaryColor = primaryColor,
                                secondaryColor = secondaryColor,
                                mutedColor = mutedColor,
                                embeddedInPlayer = embeddedInPlayer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 28.dp),
                            )
                        }
                    } else {
                        items(
                            items = upcomingEntries,
                            key = { (idx, track) -> "up_${idx}_${track.id}" },
                        ) { (idx, track) ->
                            QueueTrackRow(
                                track = track,
                                isMuted = false,
                                canMoveUp = idx > minReorderIdx,
                                canMoveDown = idx < queue.lastIndex,
                                textPrimary = primaryColor,
                                textSecondary = secondaryColor,
                                textMuted = mutedColor,
                                embeddedInPlayer = embeddedInPlayer,
                                onClick = { onJumpTo(idx) },
                                onMoveUp = { onReorder(idx, idx - 1) },
                                onMoveDown = { onReorder(idx, idx + 1) },
                                onRemove = { onRemove(idx) },
                            )
                        }
                    }

                    if (earlierEntries.isNotEmpty()) {
                        item(key = "earlier_header") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { showEarlier = !showEarlier }
                                    .padding(horizontal = 4.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Played earlier (${earlierEntries.size})",
                                    color = mutedColor,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                                Icon(
                                    imageVector = if (showEarlier) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = if (showEarlier) "Hide earlier" else "Show earlier",
                                    tint = mutedColor,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                        if (showEarlier) {
                            items(
                                items = earlierEntries,
                                key = { (idx, track) -> "prev_${idx}_${track.id}" },
                            ) { (idx, track) ->
                                QueueTrackRow(
                                    track = track,
                                    isMuted = true,
                                    canMoveUp = false,
                                    canMoveDown = false,
                                    textPrimary = primaryColor,
                                    textSecondary = secondaryColor,
                                    textMuted = mutedColor,
                                    embeddedInPlayer = embeddedInPlayer,
                                    onClick = { onJumpTo(idx) },
                                    onMoveUp = {},
                                    onMoveDown = {},
                                    onRemove = { onRemove(idx) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NowPlayingCard(
    track: Track,
    accentColor: Color,
    primaryColor: Color,
    secondaryColor: Color,
    mutedColor: Color,
    embeddedInPlayer: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val cardBg by animateColorAsState(
        targetValue = when {
            embeddedInPlayer && hovered -> Color(0x22FFFFFF)
            embeddedInPlayer -> GlassNowPlaying
            hovered -> QueueCardHoverBg
            else -> QueueCardBg
        },
        animationSpec = tween(140),
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .hoverable(interactionSource)
            .background(cardBg)
            .border(1.dp, Color(0x16FFFFFF), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TrackArtwork(
            coverUrl = track.coverUrl,
            contentDescription = track.title,
            sizeDp = 50,
            cornerDp = 10,
            iconTint = accentColor,
            embeddedInPlayer = embeddedInPlayer,
        )
        Spacer(Modifier.width(12.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = track.title,
                color = primaryColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val metaLine = if (track.durationMs > 0L) {
                "${track.artist} · ${formatQueueDuration(track.durationMs)}"
            } else {
                track.artist
            }
            Text(
                text = metaLine,
                color = secondaryColor,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(10.dp))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(if (embeddedInPlayer) Color(0x1EFFFFFF) else accentColor.copy(alpha = 0.14f))
                .padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = null,
                tint = if (embeddedInPlayer) Color.White else accentColor,
                modifier = Modifier.size(12.dp),
            )
            Text(
                text = "Playing",
                color = if (embeddedInPlayer) Color.White else accentColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun QueueTrackRow(
    track: Track,
    isMuted: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    textPrimary: Color,
    textSecondary: Color,
    textMuted: Color,
    embeddedInPlayer: Boolean,
    onClick: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val rowBg by animateColorAsState(
        targetValue = when {
            embeddedInPlayer && hovered -> GlassTrackHover
            embeddedInPlayer -> GlassTrack
            hovered -> QueueCardHoverBg
            else -> QueueCardBg
        },
        animationSpec = tween(140),
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (isMuted) 0.62f else 1f)
            .clip(RoundedCornerShape(12.dp))
            .hoverable(interactionSource)
            .background(rowBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TrackArtwork(
            coverUrl = track.coverUrl,
            contentDescription = track.title,
            sizeDp = 42,
            cornerDp = 8,
            iconTint = textMuted,
            embeddedInPlayer = embeddedInPlayer,
        )
        Spacer(Modifier.width(12.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                text = track.title,
                color = textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val subtitle = if (track.durationMs > 0L) {
                "${track.artist} · ${formatQueueDuration(track.durationMs)}"
            } else {
                track.artist
            }
            Text(
                text = subtitle,
                color = textSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (canMoveUp) {
                IconButton(onClick = onMoveUp, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowUpward,
                        contentDescription = "Move up",
                        tint = textSecondary,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
            if (canMoveDown) {
                IconButton(onClick = onMoveDown, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowDownward,
                        contentDescription = "Move down",
                        tint = textSecondary,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
            IconButton(onClick = onRemove, modifier = Modifier.size(28.dp)) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Remove",
                    tint = textMuted,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}

@Composable
private fun ActionPill(
    label: String,
    icon: ImageVector,
    enabled: Boolean,
    tint: Color,
    embeddedInPlayer: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val bg by animateColorAsState(
        targetValue = when {
            embeddedInPlayer && hovered && enabled -> GlassPillHover
            embeddedInPlayer -> GlassPill
            hovered && enabled -> QueuePillHoverBg
            else -> QueuePillBg
        },
        animationSpec = tween(140),
    )

    Row(
        modifier = Modifier
            .alpha(if (enabled) 1f else 0.38f)
            .clip(RoundedCornerShape(50))
            .hoverable(interactionSource)
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(13.dp),
        )
        Text(
            text = label,
            color = tint,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun TrackArtwork(
    coverUrl: String?,
    contentDescription: String,
    sizeDp: Int,
    cornerDp: Int,
    iconTint: Color,
    embeddedInPlayer: Boolean,
) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(cornerDp.dp))
            .background(if (embeddedInPlayer) Color(0x18FFFFFF) else QueuePillBg),
        contentAlignment = Alignment.Center,
    ) {
        if (!coverUrl.isNullOrBlank()) {
            AsyncImage(
                model = coverUrl,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size((sizeDp * 0.44f).dp),
            )
        }
    }
}

@Composable
private fun EmptyQueueState(
    hasCurrent: Boolean,
    primaryColor: Color,
    secondaryColor: Color,
    mutedColor: Color,
    embeddedInPlayer: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (embeddedInPlayer) GlassTrack else QueueCardBg)
            .padding(horizontal = 24.dp, vertical = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(if (embeddedInPlayer) GlassPill else QueuePillBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.QueueMusic,
                    contentDescription = null,
                    tint = secondaryColor,
                    modifier = Modifier.size(20.dp),
                )
            }
            Text(
                text = if (hasCurrent) "Nothing else queued" else "Your queue is empty",
                color = primaryColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            Text(
                text = if (hasCurrent) {
                    "Play an album or add tracks to keep listening."
                } else {
                    "Select a song to start your listening session."
                },
                color = mutedColor,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun formatQueueDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    val secStr = if (secs < 10L) "0$secs" else "$secs"
    return "$mins:$secStr"
}

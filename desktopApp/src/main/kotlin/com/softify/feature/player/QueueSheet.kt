package com.softify.feature.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.softify.core.design.SoftifyTokens
import com.softify.core.model.Track

private val QueuePanelBg = Color(0xFF0B0C0E)
private val QueueBorder = Color(0x14FFFFFF)
private val QueueCardBg = Color(0xFF141519)
private val QueuePillBg = Color(0xFF1D1D22)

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
                            color = QueueBorder,
                            start = Offset(stroke / 2f, 0f),
                            end = Offset(stroke / 2f, size.height),
                            strokeWidth = stroke,
                        )
                    }
                },
            )
            .padding(horizontal = if (embeddedInPlayer) 24.dp else 18.dp, vertical = if (embeddedInPlayer) 12.dp else 20.dp),
    ) {
        // Header (hide redundant Queue title + X button when embedded under player segmented pill)
        if (!embeddedInPlayer) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Queue",
                        color = Color.White,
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
                        color = tokens.textSecondary,
                        fontSize = 12.sp,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(QueuePillBg)
                        .border(1.dp, QueueBorder, CircleShape)
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close Queue",
                        tint = tokens.textPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        } else {
            Spacer(Modifier.height(6.dp))
        }

        // Now Playing section
        if (currentTrack != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(bottom = 8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(tokens.accent),
                )
                Text(
                    text = "NOW PLAYING",
                    color = tokens.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp,
                )
            }
            NowPlayingCard(
                track = currentTrack,
                accentColor = tokens.accent,
                textSecondary = if (embeddedInPlayer) Color(0xB8FFFFFF) else tokens.textSecondary,
                textMuted = if (embeddedInPlayer) Color(0x88FFFFFF) else tokens.textMuted,
                embeddedInPlayer = embeddedInPlayer,
                onClick = { onJumpTo(currentIndex) },
            )
            Spacer(Modifier.height(18.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(QueueBorder),
            )
            Spacer(Modifier.height(14.dp))
        }

        // Up Next header + Shuffle/Clear pills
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
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(QueuePillBg)
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = "${upcomingEntries.size}",
                        color = tokens.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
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
                    tint = tokens.textPrimary,
                    onClick = onShuffleUpcoming,
                )
                ActionPill(
                    label = "Clear",
                    icon = Icons.Rounded.DeleteOutline,
                    enabled = upcomingEntries.isNotEmpty(),
                    tint = tokens.textSecondary,
                    onClick = onClearUpcoming,
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Upcoming list / Empty state
        AnimatedContent(
            targetState = upcomingEntries.isEmpty() && earlierEntries.isEmpty(),
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { isCompletelyEmpty ->
            if (isCompletelyEmpty) {
                EmptyQueueState(
                    hasCurrent = currentTrack != null,
                    textSecondary = tokens.textSecondary,
                    textMuted = tokens.textMuted,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (upcomingEntries.isEmpty()) {
                        item(key = "empty_up_next") {
                            EmptyQueueState(
                                hasCurrent = currentTrack != null,
                                textSecondary = tokens.textSecondary,
                                textMuted = tokens.textMuted,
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
                                textPrimary = if (embeddedInPlayer) Color.White else tokens.textPrimary,
                                textSecondary = if (embeddedInPlayer) Color(0xB8FFFFFF) else tokens.textSecondary,
                                textMuted = if (embeddedInPlayer) Color(0x88FFFFFF) else tokens.textMuted,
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
                                    color = tokens.textMuted,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                                Icon(
                                    imageVector = if (showEarlier) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = if (showEarlier) "Hide earlier" else "Show earlier",
                                    tint = tokens.textMuted,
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
                                    textPrimary = if (embeddedInPlayer) Color.White else tokens.textPrimary,
                                    textSecondary = if (embeddedInPlayer) Color(0xB8FFFFFF) else tokens.textSecondary,
                                    textMuted = if (embeddedInPlayer) Color(0x88FFFFFF) else tokens.textMuted,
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
    textSecondary: Color,
    textMuted: Color,
    embeddedInPlayer: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (embeddedInPlayer) {
                    Brush.horizontalGradient(listOf(Color(0x28FFFFFF), Color(0x14FFFFFF)))
                } else {
                    Brush.horizontalGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.14f),
                            QueueCardBg,
                        ),
                    )
                },
            )
            .then(
                if (embeddedInPlayer) Modifier
                else Modifier.border(1.dp, accentColor.copy(alpha = 0.28f), RoundedCornerShape(16.dp)),
            )
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TrackArtwork(
            coverUrl = track.coverUrl,
            contentDescription = track.title,
            sizeDp = 50,
            cornerDp = 10,
            iconTint = accentColor,
        )
        Spacer(Modifier.width(12.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = track.title,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = track.artist,
                color = textSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (track.durationMs > 0L) {
                Text(
                    text = formatQueueDuration(track.durationMs),
                    color = textMuted,
                    fontSize = 11.sp,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(accentColor.copy(alpha = 0.18f))
                .border(1.dp, accentColor.copy(alpha = 0.42f), RoundedCornerShape(50))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(12.dp),
            )
            Text(
                text = "Playing",
                color = accentColor,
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
    embeddedInPlayer: Boolean = false,
    onClick: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (isMuted) 0.65f else 1f)
            .clip(RoundedCornerShape(12.dp))
            .background(if (embeddedInPlayer) Color(0x16FFFFFF) else QueueCardBg)
            .then(
                if (embeddedInPlayer) Modifier
                else Modifier.border(1.dp, Color(0x0DFFFFFF), RoundedCornerShape(12.dp)),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TrackArtwork(
            coverUrl = track.coverUrl,
            contentDescription = track.title,
            sizeDp = 42,
            cornerDp = 8,
            iconTint = textMuted,
        )
        Spacer(Modifier.width(10.dp))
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
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    tint: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .alpha(if (enabled) 1f else 0.38f)
            .clip(RoundedCornerShape(50))
            .background(QueuePillBg)
            .border(1.dp, QueueBorder, RoundedCornerShape(50))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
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
) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(cornerDp.dp))
            .background(QueuePillBg),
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
    textSecondary: Color,
    textMuted: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (textMuted == Color(0x88FFFFFF)) Color(0x12FFFFFF) else QueueCardBg.copy(alpha = 0.35f))
            .padding(horizontal = 24.dp, vertical = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(QueuePillBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.QueueMusic,
                    contentDescription = null,
                    tint = textSecondary,
                    modifier = Modifier.size(20.dp),
                )
            }
            Text(
                text = if (hasCurrent) "Nothing else queued" else "Your queue is empty",
                color = Color.White,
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
                color = textMuted,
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

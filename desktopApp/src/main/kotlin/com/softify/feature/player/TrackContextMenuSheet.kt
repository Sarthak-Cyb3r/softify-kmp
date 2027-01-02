package com.softify.feature.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddToQueue
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.softify.core.model.Track

private val SheetSurface = Color(0xFF141418)
private val SheetPill = Color(0xFF1D1D24)
private val SheetPillHover = Color(0xFF262630)
private val SheetDismissBg = Color(0xFF23232C)
private val SheetDismissHover = Color(0xFF2D2D38)
private val SheetHandle = Color(0x38FFFFFF)
private val SheetTextPrimary = Color(0xFFF5F5F7)
private val SheetTextSecondary = Color(0xFFA1A1AA)
private val SheetChevron = Color(0xFF71717A)
private val SheetHeartActive = Color(0xFFFF5C77)
private val SheetAudioLabGreen = Color(0xFF4ADE80)

@Composable
fun TrackContextMenuSheet(
    track: Track,
    isLiked: Boolean = track.isLiked,
    onDismiss: () -> Unit,
    onToggleLike: (Track) -> Unit = {},
    onPlayNext: (Track) -> Unit = {},
    onAddToQueue: (Track) -> Unit = {},
    onAddToPlaylist: (Track) -> Unit = {},
    onViewArtist: (String) -> Unit = {},
    onViewAlbum: (String, String) -> Unit = { _, _ -> },
    onShare: (Track) -> Unit = {},
    onOpenAudioLab: () -> Unit = {},
    onStartRadio: (Track) -> Unit = {},
    onOpenSleepTimer: () -> Unit = {},
    onToggleRomanize: () -> Unit = {},
    romanizeEnabled: Boolean = false,
    onOpenLyricsProvider: () -> Unit = {},
    onOpenLyricsOffset: () -> Unit = {},
    sleepTimerLabel: String = "Off",
) {
    val sheetShape = RoundedCornerShape(24.dp)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xA6000000))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                )
                .padding(horizontal = 16.dp, vertical = 20.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .shadow(
                        elevation = 28.dp,
                        shape = sheetShape,
                        ambientColor = Color(0xB8000000),
                        spotColor = Color(0xB8000000),
                    )
                    .clip(sheetShape)
                    .background(SheetSurface)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Drag handle
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(SheetHandle),
                )

                Spacer(Modifier.height(16.dp))

                // Header row: cover art + title + artist + heart toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(SheetPill),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (!track.coverUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = track.coverUrl,
                                contentDescription = track.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = SheetTextSecondary,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = track.title,
                            color = SheetTextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = track.artist,
                            color = SheetTextSecondary,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    val heartInteraction = remember { MutableInteractionSource() }
                    val heartHovered by heartInteraction.collectIsHoveredAsState()
                    val heartBg by animateColorAsState(
                        targetValue = if (heartHovered) SheetPillHover else SheetPill,
                        animationSpec = tween(140),
                    )
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .hoverable(heartInteraction)
                            .background(heartBg)
                            .clickable { onToggleLike(track) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = if (isLiked) "Unlike track" else "Like track",
                            tint = if (isLiked) SheetHeartActive else SheetTextPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                // Video-matched 2x2 action grid: Start radio | Add to playlist / Equalizer | Sleep timer
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SheetGridActionTile(
                            label = "Start radio",
                            icon = Icons.Rounded.Radio,
                            onClick = {
                                onStartRadio(track)
                                onDismiss()
                            },
                            modifier = Modifier.weight(1f),
                        )
                        SheetGridActionTile(
                            label = "Add to playlist",
                            icon = Icons.Rounded.PlaylistAdd,
                            onClick = {
                                onAddToPlaylist(track)
                                onDismiss()
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SheetGridActionTile(
                            label = "Equalizer",
                            icon = Icons.Rounded.GraphicEq,
                            onClick = {
                                onOpenAudioLab()
                                onDismiss()
                            },
                            modifier = Modifier.weight(1f),
                        )
                        SheetGridActionTile(
                            label = if (sleepTimerLabel == "Off") "Sleep timer" else sleepTimerLabel,
                            icon = Icons.Rounded.Schedule,
                            onClick = {
                                onOpenSleepTimer()
                                onDismiss()
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Vertical stack of borderless #1D1D24 bento pill rows (video-matched)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SheetPillActionRow(
                        label = "Play next",
                        icon = Icons.Rounded.QueuePlayNext,
                        onClick = {
                            onPlayNext(track)
                            onDismiss()
                        },
                    )
                    SheetPillActionRow(
                        label = "Add to queue",
                        icon = Icons.Rounded.AddToQueue,
                        onClick = {
                            onAddToQueue(track)
                            onDismiss()
                        },
                    )
                    SheetPillActionRow(
                        label = "Romanize lyrics",
                        trailingText = if (romanizeEnabled) "ON" else "OFF",
                        icon = Icons.Rounded.Translate,
                        iconTint = if (romanizeEnabled) SheetAudioLabGreen else SheetTextPrimary,
                        onClick = {
                            onToggleRomanize()
                            onDismiss()
                        },
                    )
                    SheetPillActionRow(
                        label = "Lyrics provider",
                        icon = Icons.Rounded.Subtitles,
                        onClick = {
                            onOpenLyricsProvider()
                            onDismiss()
                        },
                    )
                    SheetPillActionRow(
                        label = "Lyrics offset",
                        icon = Icons.Rounded.Tune,
                        onClick = {
                            onOpenLyricsOffset()
                            onDismiss()
                        },
                    )
                    SheetPillActionRow(
                        label = "View artist",
                        trailingText = track.artist,
                        icon = Icons.Rounded.Person,
                        onClick = {
                            onViewArtist(track.artist)
                            onDismiss()
                        },
                    )
                    SheetPillActionRow(
                        label = "View album",
                        trailingText = track.album,
                        icon = Icons.Rounded.Album,
                        onClick = {
                            onViewAlbum(track.album ?: track.title, track.artist)
                            onDismiss()
                        },
                    )
                    SheetPillActionRow(
                        label = "Share",
                        icon = Icons.Rounded.Share,
                        onClick = {
                            onShare(track)
                            onDismiss()
                        },
                    )
                }

                Spacer(Modifier.height(14.dp))

                // Dismiss pill
                val dismissInteraction = remember { MutableInteractionSource() }
                val dismissHovered by dismissInteraction.collectIsHoveredAsState()
                val dismissBg by animateColorAsState(
                    targetValue = if (dismissHovered) SheetDismissHover else SheetDismissBg,
                    animationSpec = tween(140),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .clip(RoundedCornerShape(50))
                        .hoverable(dismissInteraction)
                        .background(dismissBg)
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Close",
                        color = SheetTextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                Spacer(Modifier.height(2.dp))
            }
        }
    }
}

@Composable
private fun SheetGridActionTile(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val bg by animateColorAsState(
        targetValue = if (hovered) SheetPillHover else SheetPill,
        animationSpec = tween(140),
    )

    Column(
        modifier = modifier
            .height(74.dp)
            .clip(RoundedCornerShape(14.dp))
            .hoverable(interactionSource)
            .background(bg)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = SheetTextPrimary,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = label,
            color = SheetTextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SheetPillActionRow(
    label: String,
    icon: ImageVector,
    iconTint: Color = SheetTextPrimary,
    trailingText: String? = null,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val bg by animateColorAsState(
        targetValue = if (hovered) SheetPillHover else SheetPill,
        animationSpec = tween(140),
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(14.dp))
            .hoverable(interactionSource)
            .background(bg)
            .clickable { onClick() }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = iconTint,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = label,
            color = SheetTextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!trailingText.isNullOrBlank()) {
            Text(
                text = trailingText,
                color = SheetTextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 140.dp),
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = SheetChevron,
            modifier = Modifier.size(18.dp),
        )
    }
}

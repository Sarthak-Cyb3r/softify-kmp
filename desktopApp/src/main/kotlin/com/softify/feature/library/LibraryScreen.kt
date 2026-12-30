package com.softify.feature.library

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.softify.core.design.AudioLabPalette
import com.softify.core.design.SoftifyTokens
import com.softify.core.model.Playlist
import com.softify.core.model.Track

@Composable
fun LibraryScreen(
    likes: List<Track>,
    history: List<Track>,
    queue: List<Track>,
    onPlayTrack: (Track) -> Unit,
    playlists: List<Playlist> = emptyList(),
    onCreatePlaylist: (String) -> Unit = {},
    onOpenPlaylist: (Playlist) -> Unit = {},
    onDeletePlaylist: (Playlist) -> Unit = {},
    onOpenWrapped: () -> Unit = {},
    onPlayAll: (List<Track>, Int) -> Unit = { list, i -> list.getOrNull(i)?.let(onPlayTrack) },
) {
    val tokens = SoftifyTokens.current
    val cardColor = if (tokens.isGlass) tokens.card else AudioLabPalette.Card
    val borderColor = if (tokens.isGlass) tokens.glassBorder else AudioLabPalette.CardBorder
    val wellColor = if (tokens.isGlass) tokens.surfaceElevated else AudioLabPalette.Well

    var tab by remember { mutableStateOf("Liked") }
    var newPlaylistName by remember { mutableStateOf("") }

    val items = when (tab) {
        "Liked" -> likes
        "History" -> history
        else -> queue
    }

    fun submitPlaylist() {
        val trimmed = newPlaylistName.trim()
        if (trimmed.isNotEmpty()) {
            onCreatePlaylist(trimmed)
            newPlaylistName = ""
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.background)
            .padding(horizontal = 24.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Header row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "Library",
                    color = tokens.textPrimary,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "${likes.size} liked · ${playlists.size} playlists · ${history.size} played",
                    color = tokens.textSecondary,
                    fontSize = 12.sp,
                )
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(wellColor)
                    .border(1.dp, borderColor, RoundedCornerShape(50))
                    .clickable(onClick = onOpenWrapped)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = tokens.accent,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = "Wrapped",
                    color = tokens.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        // Pill bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf("Liked", "Playlists", "History", "Queue").forEach { name ->
                val active = tab == name
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (active) AudioLabPalette.PillActiveBg else wellColor)
                        .border(
                            width = 1.dp,
                            color = if (active) Color.Transparent else borderColor,
                            shape = RoundedCornerShape(50),
                        )
                        .clickable { tab = name }
                        .padding(horizontal = 18.dp, vertical = 9.dp),
                ) {
                    Text(
                        text = name,
                        color = if (active) AudioLabPalette.PillActiveFg else AudioLabPalette.PillInactiveFg,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        // Sub-header count + Play All pill
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val countLabel = when (tab) {
                "Liked" -> "${likes.size} ${if (likes.size == 1) "liked track" else "liked tracks"}"
                "Playlists" -> "${playlists.size} ${if (playlists.size == 1) "playlist" else "playlists"}"
                "History" -> "${history.size} ${if (history.size == 1) "recent track" else "recent tracks"}"
                else -> "${queue.size} ${if (queue.size == 1) "queued track" else "queued tracks"}"
            }
            Text(
                text = countLabel,
                color = tokens.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
            if (tab != "Playlists" && items.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.White)
                        .clickable { onPlayAll(items, 0) }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = Color.Black,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Play All",
                        color = Color.Black,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        if (tab == "Playlists") {
            // Playlist creation bento well
            Surface(
                shape = RoundedCornerShape(AudioLabPalette.SubCardRadius),
                color = cardColor,
                border = BorderStroke(AudioLabPalette.BorderWidth, borderColor),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(wellColor)
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (newPlaylistName.isEmpty()) {
                            Text(
                                text = "New playlist name...",
                                color = tokens.textMuted,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = newPlaylistName,
                            onValueChange = { newPlaylistName = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = tokens.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            cursorBrush = SolidColor(tokens.accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { submitPlaylist() }),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    val canCreate = newPlaylistName.isNotBlank()
                    Box(
                        modifier = Modifier
                            .height(42.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (canCreate) Color.White else wellColor)
                            .clickable(enabled = canCreate) { submitPlaylist() }
                            .padding(horizontal = 18.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Create",
                            color = if (canCreate) Color.Black else tokens.textMuted,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            if (playlists.isEmpty()) {
                LibraryEmptyState(
                    icon = Icons.Rounded.LibraryMusic,
                    title = "No playlists yet",
                    subtitle = "Create a playlist above to organize your favorite tracks.",
                    cardColor = cardColor,
                    borderColor = borderColor,
                    wellColor = wellColor,
                    accent = tokens.accent,
                    textPrimary = tokens.textPrimary,
                    textSecondary = tokens.textSecondary,
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    items(playlists, key = { it.id }) { pl ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(AudioLabPalette.SubCardRadius))
                                .background(cardColor)
                                .border(
                                    AudioLabPalette.BorderWidth,
                                    borderColor,
                                    RoundedCornerShape(AudioLabPalette.SubCardRadius),
                                )
                                .clickable { onOpenPlaylist(pl) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(wellColor),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (!pl.coverUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = pl.coverUrl,
                                        contentDescription = pl.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.LibraryMusic,
                                        contentDescription = null,
                                        tint = tokens.accent,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = pl.name,
                                    color = tokens.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${pl.trackIds.size} ${if (pl.trackIds.size == 1) "track" else "tracks"}",
                                    color = tokens.textSecondary,
                                    fontSize = 12.sp,
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(wellColor)
                                        .clickable { onDeletePlaylist(pl) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete playlist",
                                        tint = tokens.textMuted,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = tokens.textMuted,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        } else {
            if (items.isEmpty()) {
                val (icon, title, subtitle) = when (tab) {
                    "Liked" -> Triple(
                        Icons.Rounded.FavoriteBorder,
                        "No liked songs yet",
                        "Tap the heart on any track to save it here.",
                    )
                    "History" -> Triple(
                        Icons.Rounded.History,
                        "Nothing played yet",
                        "Tracks you listen to will show up in your history.",
                    )
                    else -> Triple(
                        Icons.Rounded.QueueMusic,
                        "Your queue is empty",
                        "Add tracks from Search or hit Play All to start listening.",
                    )
                }
                LibraryEmptyState(
                    icon = icon,
                    title = title,
                    subtitle = subtitle,
                    cardColor = cardColor,
                    borderColor = borderColor,
                    wellColor = wellColor,
                    accent = tokens.accent,
                    textPrimary = tokens.textPrimary,
                    textSecondary = tokens.textSecondary,
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    itemsIndexed(items, key = { idx, t -> "${tab}_${idx}_${t.id}" }) { idx, track ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(AudioLabPalette.SubCardRadius))
                                .background(cardColor)
                                .border(
                                    AudioLabPalette.BorderWidth,
                                    borderColor,
                                    RoundedCornerShape(AudioLabPalette.SubCardRadius),
                                )
                                .clickable { onPlayAll(items, idx) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(wellColor),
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
                                        tint = tokens.textMuted,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = track.title,
                                    color = tokens.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = listOfNotNull(
                                        track.artist,
                                        track.album?.takeIf { it.isNotBlank() },
                                    ).joinToString(" · "),
                                    color = tokens.textSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (track.durationMs > 0L) {
                                Text(
                                    text = formatDuration(track.durationMs),
                                    color = tokens.textMuted,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(wellColor)
                                    .clickable { onPlayAll(items, idx) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Play",
                                    tint = tokens.textPrimary,
                                    modifier = Modifier.size(18.dp),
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
private fun LibraryEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    cardColor: Color,
    borderColor: Color,
    wellColor: Color,
    accent: Color,
    textPrimary: Color,
    textSecondary: Color,
) {
    Surface(
        shape = RoundedCornerShape(AudioLabPalette.CardRadius),
        color = cardColor,
        border = BorderStroke(AudioLabPalette.BorderWidth, borderColor),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(wellColor),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(22.dp),
                )
            }
            Text(
                text = title,
                color = textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = subtitle,
                color = textSecondary,
                fontSize = 12.sp,
            )
        }
    }
}

private fun formatDuration(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}

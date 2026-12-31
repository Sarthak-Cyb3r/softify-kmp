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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.softify.core.design.SoftifyTokens
import com.softify.core.model.Playlist
import com.softify.core.model.Track

private val LibraryTabs = listOf("All", "Liked", "Playlists", "History", "Queue")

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
    val canvasColor = if (tokens.isGlass) tokens.background else Color(0xFF0A0A0A)
    val cardColor = if (tokens.isGlass) tokens.card else Color(0xFF161616)
    val searchBarColor = if (tokens.isGlass) tokens.surfaceElevated else Color(0xFF1C1C1C)
    val wellColor = if (tokens.isGlass) tokens.surfaceElevated else Color(0xFF242424)
    val borderColor = if (tokens.isGlass) tokens.glassBorder else Color(0x1FFFFFFF)
    val chipInactiveBg = if (tokens.isGlass) tokens.surfaceElevated else Color(0xFF1E1E1E)

    var tab by remember { mutableStateOf("All") }
    var libraryQuery by remember { mutableStateOf("") }
    var newPlaylistName by remember { mutableStateOf("") }

    val allTracks = remember(likes, history, queue) {
        (likes + history + queue).distinctBy { it.id }
    }
    val albumCount = remember(allTracks) {
        allTracks.mapNotNull { it.album?.takeIf(String::isNotBlank)?.lowercase() }.distinct().size
    }
    val artistCount = remember(allTracks) {
        allTracks.map { it.artist.trim().lowercase() }.filter { it.isNotEmpty() }.distinct().size
    }
    val recentTracks = remember(history, allTracks) {
        history.ifEmpty { allTracks }
    }

    val normalizedQuery = libraryQuery.trim()
    val filteredPlaylists = remember(playlists, normalizedQuery) {
        if (normalizedQuery.isEmpty()) playlists
        else playlists.filter { it.name.contains(normalizedQuery, ignoreCase = true) }
    }
    val baseTracks = when (tab) {
        "Liked" -> likes
        "History" -> history
        "Queue" -> queue
        else -> allTracks
    }
    val filteredTracks = remember(baseTracks, normalizedQuery) {
        if (normalizedQuery.isEmpty()) baseTracks
        else baseTracks.filter {
            it.title.contains(normalizedQuery, ignoreCase = true) ||
                it.artist.contains(normalizedQuery, ignoreCase = true) ||
                (it.album?.contains(normalizedQuery, ignoreCase = true) == true)
        }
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
            .background(canvasColor)
            .padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Bold Mochy "Library" header (no Rewrap 26" banner)
        Text(
            text = "Library",
            color = Color.White,
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.5).sp,
        )

        // Inline #1C1C1C "Search your library" filter input
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(50))
                .background(searchBarColor)
                .border(1.dp, Color(0xFF262626), RoundedCornerShape(50))
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = Color(0xFF8E8E93),
                modifier = Modifier.size(19.dp),
            )
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (libraryQuery.isEmpty()) {
                    Text(
                        text = "Search your library",
                        color = Color(0xFF8E8E93),
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = libraryQuery,
                    onValueChange = { libraryQuery = it },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    cursorBrush = SolidColor(Color.White),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (libraryQuery.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF2A2A2A))
                        .clickable { libraryQuery = "" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear filter",
                        tint = Color(0xFFE5E5E5),
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }

        // Horizontal filter chips with solid #FFFFFF / #0A0A0A active pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LibraryTabs.forEach { name ->
                val active = tab == name
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (active) Color.White else chipInactiveBg)
                        .border(
                            width = 1.dp,
                            color = if (active) Color.Transparent else Color(0xFF2A2A2A),
                            shape = RoundedCornerShape(50),
                        )
                        .clickable { tab = name }
                        .padding(horizontal = 18.dp, vertical = 9.dp),
                ) {
                    Text(
                        text = name,
                        color = if (active) Color(0xFF0A0A0A) else Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        when {
            tab == "All" && normalizedQuery.isNotEmpty() -> {
                if (filteredTracks.isEmpty() && filteredPlaylists.isEmpty()) {
                    LibraryEmptyState(
                        icon = Icons.Rounded.Search,
                        title = "No matches found",
                        subtitle = "Nothing in your library matched \"$normalizedQuery\".",
                        cardColor = cardColor,
                        borderColor = borderColor,
                        wellColor = wellColor,
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 28.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        if (filteredPlaylists.isNotEmpty()) {
                            item(key = "filter_pl_header") {
                                Text(
                                    text = "Playlists (${filteredPlaylists.size})",
                                    color = Color(0xFF8E8E93),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp),
                                )
                            }
                            items(filteredPlaylists, key = { "all_pl_${it.id}" }) { pl ->
                                LibraryPlaylistRow(
                                    playlist = pl,
                                    cardColor = cardColor,
                                    borderColor = borderColor,
                                    wellColor = wellColor,
                                    onOpen = { onOpenPlaylist(pl) },
                                    onDelete = { onDeletePlaylist(pl) },
                                )
                            }
                        }
                        if (filteredTracks.isNotEmpty()) {
                            item(key = "filter_tr_header") {
                                Text(
                                    text = "Tracks (${filteredTracks.size})",
                                    color = Color(0xFF8E8E93),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(start = 2.dp, top = if (filteredPlaylists.isNotEmpty()) 8.dp else 2.dp, bottom = 2.dp),
                                )
                            }
                            itemsIndexed(filteredTracks, key = { idx, t -> "all_${idx}_${t.id}" }) { idx, track ->
                                LibraryTrackRow(
                                    track = track,
                                    cardColor = cardColor,
                                    borderColor = borderColor,
                                    wellColor = wellColor,
                                    onClick = { onPlayAll(filteredTracks, idx) },
                                )
                            }
                        }
                    }
                }
            }

            tab == "All" -> {
                val songCovers = remember(allTracks) { allTracks.mapNotNull { it.coverUrl?.takeIf(String::isNotBlank) }.take(2) }
                val playlistCovers = remember(playlists) { playlists.mapNotNull { it.coverUrl?.takeIf(String::isNotBlank) }.take(2) }
                val albumCovers = remember(allTracks) {
                    allTracks.filter { !it.album.isNullOrBlank() && !it.coverUrl.isNullOrBlank() }
                        .distinctBy { it.album!!.lowercase() }
                        .mapNotNull { it.coverUrl }
                        .take(2)
                }
                val artistCovers = remember(allTracks) {
                    allTracks.filter { !it.coverUrl.isNullOrBlank() }
                        .distinctBy { it.artist.trim().lowercase() }
                        .mapNotNull { it.coverUrl }
                        .take(2)
                }
                val recentCovers = remember(recentTracks) { recentTracks.mapNotNull { it.coverUrl?.takeIf(String::isNotBlank) }.take(2) }
                val likedCovers = remember(likes) { likes.mapNotNull { it.coverUrl?.takeIf(String::isNotBlank) }.take(2) }

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(top = 2.dp, bottom = 28.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    item(key = "bento_row_1") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            BentoCounterCard(
                                label = "Songs",
                                count = allTracks.size,
                                coverUrls = songCovers,
                                primaryIcon = Icons.Rounded.MusicNote,
                                secondaryIcon = Icons.Rounded.QueueMusic,
                                primaryTint = Color(0xFF2B4162),
                                secondaryTint = Color(0xFF1F2D42),
                                cardColor = cardColor,
                                borderColor = borderColor,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    tab = when {
                                        history.isNotEmpty() -> "History"
                                        likes.isNotEmpty() -> "Liked"
                                        else -> "Queue"
                                    }
                                },
                            )
                            BentoCounterCard(
                                label = "Playlists",
                                count = playlists.size,
                                coverUrls = playlistCovers,
                                primaryIcon = Icons.Rounded.LibraryMusic,
                                secondaryIcon = Icons.Rounded.MusicNote,
                                primaryTint = Color(0xFF3E315E),
                                secondaryTint = Color(0xFF29203E),
                                cardColor = cardColor,
                                borderColor = borderColor,
                                modifier = Modifier.weight(1f),
                                onClick = { tab = "Playlists" },
                            )
                        }
                    }

                    item(key = "bento_row_2") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            BentoCounterCard(
                                label = "Albums",
                                count = albumCount,
                                coverUrls = albumCovers,
                                primaryIcon = Icons.Rounded.Album,
                                secondaryIcon = Icons.Rounded.MusicNote,
                                primaryTint = Color(0xFF204B47),
                                secondaryTint = Color(0xFF163331),
                                cardColor = cardColor,
                                borderColor = borderColor,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    tab = when {
                                        likes.isNotEmpty() -> "Liked"
                                        history.isNotEmpty() -> "History"
                                        else -> "Queue"
                                    }
                                },
                            )
                            BentoCounterCard(
                                label = "Artists",
                                count = artistCount,
                                coverUrls = artistCovers,
                                primaryIcon = Icons.Rounded.Person,
                                secondaryIcon = Icons.Rounded.MusicNote,
                                primaryTint = Color(0xFF5A3924),
                                secondaryTint = Color(0xFF3B2517),
                                cardColor = cardColor,
                                borderColor = borderColor,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    tab = when {
                                        history.isNotEmpty() -> "History"
                                        likes.isNotEmpty() -> "Liked"
                                        else -> "Queue"
                                    }
                                },
                            )
                        }
                    }

                    item(key = "bento_recent") {
                        BentoWideCard(
                            label = "Recently added",
                            count = recentTracks.size,
                            subtitle = recentTracks.firstOrNull()?.let { "${it.title} · ${it.artist}" }
                                ?: "Your latest plays & queued tracks",
                            coverUrls = recentCovers,
                            primaryIcon = Icons.Rounded.History,
                            secondaryIcon = Icons.Rounded.MusicNote,
                            primaryTint = Color(0xFF29384D),
                            secondaryTint = Color(0xFF1C2634),
                            cardColor = cardColor,
                            borderColor = borderColor,
                            showPlayButton = recentTracks.isNotEmpty(),
                            onPlay = { onPlayAll(recentTracks, 0) },
                            onClick = { tab = if (history.isNotEmpty()) "History" else "Queue" },
                        )
                    }

                    item(key = "bento_liked") {
                        BentoWideCard(
                            label = "Liked",
                            count = likes.size,
                            subtitle = likes.firstOrNull()?.let { "${it.title} · ${it.artist}" }
                                ?: "Tap the heart on any song to save it here",
                            coverUrls = likedCovers,
                            primaryIcon = Icons.Rounded.Favorite,
                            secondaryIcon = Icons.Rounded.MusicNote,
                            primaryTint = Color(0xFF632333),
                            secondaryTint = Color(0xFF3D1520),
                            cardColor = cardColor,
                            borderColor = borderColor,
                            showPlayButton = likes.isNotEmpty(),
                            onPlay = { onPlayAll(likes, 0) },
                            onClick = { tab = "Liked" },
                        )
                    }
                }
            }

            else -> {
                // Sub-header count + Play All pill
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val countLabel = when (tab) {
                        "Liked" -> "${filteredTracks.size} ${if (filteredTracks.size == 1) "liked track" else "liked tracks"}"
                        "Playlists" -> "${filteredPlaylists.size} ${if (filteredPlaylists.size == 1) "playlist" else "playlists"}"
                        "History" -> "${filteredTracks.size} ${if (filteredTracks.size == 1) "recent track" else "recent tracks"}"
                        else -> "${filteredTracks.size} ${if (filteredTracks.size == 1) "queued track" else "queued tracks"}"
                    }
                    Text(
                        text = countLabel,
                        color = Color(0xFF8E8E93),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (tab != "Playlists" && filteredTracks.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.White)
                                .clickable { onPlayAll(filteredTracks, 0) }
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = Color(0xFF0A0A0A),
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Play All",
                                color = Color(0xFF0A0A0A),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                if (tab == "Playlists") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = cardColor,
                        border = BorderStroke(1.dp, borderColor),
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
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(wellColor)
                                    .padding(horizontal = 14.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (newPlaylistName.isEmpty()) {
                                    Text(
                                        text = "New playlist name...",
                                        color = Color(0xFF8E8E93),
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
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                    ),
                                    cursorBrush = SolidColor(Color.White),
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
                                    color = if (canCreate) Color(0xFF0A0A0A) else Color(0xFF8E8E93),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }

                    if (filteredPlaylists.isEmpty()) {
                        LibraryEmptyState(
                            icon = Icons.Rounded.LibraryMusic,
                            title = if (normalizedQuery.isNotEmpty()) "No matching playlists" else "No playlists yet",
                            subtitle = if (normalizedQuery.isNotEmpty()) {
                                "Try a different filter or create a new playlist above."
                            } else {
                                "Create a playlist above to organize your favorite tracks."
                            },
                            cardColor = cardColor,
                            borderColor = borderColor,
                            wellColor = wellColor,
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 28.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            items(filteredPlaylists, key = { it.id }) { pl ->
                                LibraryPlaylistRow(
                                    playlist = pl,
                                    cardColor = cardColor,
                                    borderColor = borderColor,
                                    wellColor = wellColor,
                                    onOpen = { onOpenPlaylist(pl) },
                                    onDelete = { onDeletePlaylist(pl) },
                                )
                            }
                        }
                    }
                } else {
                    if (filteredTracks.isEmpty()) {
                        val (icon, title, subtitle) = when {
                            normalizedQuery.isNotEmpty() -> Triple(
                                Icons.Rounded.Search,
                                "No matching tracks",
                                "No tracks in $tab matched \"$normalizedQuery\".",
                            )
                            tab == "Liked" -> Triple(
                                Icons.Rounded.FavoriteBorder,
                                "No liked songs yet",
                                "Tap the heart on any track to save it here.",
                            )
                            tab == "History" -> Triple(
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
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 28.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            itemsIndexed(filteredTracks, key = { idx, t -> "${tab}_${idx}_${t.id}" }) { idx, track ->
                                LibraryTrackRow(
                                    track = track,
                                    cardColor = cardColor,
                                    borderColor = borderColor,
                                    wellColor = wellColor,
                                    onClick = { onPlayAll(filteredTracks, idx) },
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
private fun BentoCounterCard(
    label: String,
    count: Int,
    coverUrls: List<String>,
    primaryIcon: ImageVector,
    secondaryIcon: ImageVector,
    primaryTint: Color,
    secondaryTint: Color,
    cardColor: Color,
    borderColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .height(128.dp)
            .clip(shape)
            .background(cardColor)
            .border(1.dp, borderColor, shape)
            .clickable(onClick = onClick),
    ) {
        // Two peeking tilted mini art/icon badges bottom-right
        BentoPeekBadge(
            coverUrl = coverUrls.getOrNull(1),
            icon = secondaryIcon,
            tint = secondaryTint,
            sizeDp = 50,
            rotation = -12f,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = (-30).dp, y = 14.dp),
        )
        BentoPeekBadge(
            coverUrl = coverUrls.getOrNull(0),
            icon = primaryIcon,
            tint = primaryTint,
            sizeDp = 58,
            rotation = 9f,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 8.dp, y = 12.dp),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                color = Color(0xFF9E9E9E),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = count.toString(),
                color = Color.White,
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-1).sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun BentoWideCard(
    label: String,
    count: Int,
    subtitle: String,
    coverUrls: List<String>,
    primaryIcon: ImageVector,
    secondaryIcon: ImageVector,
    primaryTint: Color,
    secondaryTint: Color,
    cardColor: Color,
    borderColor: Color,
    showPlayButton: Boolean,
    onPlay: () -> Unit,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(114.dp)
            .clip(shape)
            .background(cardColor)
            .border(1.dp, borderColor, shape)
            .clickable(onClick = onClick),
    ) {
        BentoPeekBadge(
            coverUrl = coverUrls.getOrNull(1),
            icon = secondaryIcon,
            tint = secondaryTint,
            sizeDp = 56,
            rotation = -11f,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = (-38).dp, y = 14.dp),
        )
        BentoPeekBadge(
            coverUrl = coverUrls.getOrNull(0),
            icon = primaryIcon,
            tint = primaryTint,
            sizeDp = 64,
            rotation = 8f,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 6.dp, y = 12.dp),
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f).padding(end = 96.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = label,
                    color = Color(0xFF9E9E9E),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = count.toString(),
                        color = Color.White,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-1).sp,
                    )
                    if (showPlayButton) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .clickable(onClick = onPlay),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Play $label",
                                tint = Color(0xFF0A0A0A),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
                Text(
                    text = subtitle,
                    color = Color(0xFF7D7D82),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun BentoPeekBadge(
    coverUrl: String?,
    icon: ImageVector,
    tint: Color,
    sizeDp: Int,
    rotation: Float,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .graphicsLayer { rotationZ = rotation }
            .clip(shape)
            .background(tint)
            .border(1.dp, Color(0x33FFFFFF), shape),
        contentAlignment = Alignment.Center,
    ) {
        if (!coverUrl.isNullOrBlank()) {
            AsyncImage(
                model = coverUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color(0xDDE5E5E5),
                modifier = Modifier.size((sizeDp * 0.44f).dp),
            )
        }
    }
}

@Composable
private fun LibraryPlaylistRow(
    playlist: Playlist,
    cardColor: Color,
    borderColor: Color,
    wellColor: Color,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(cardColor)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable(onClick = onOpen)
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
            if (!playlist.coverUrl.isNullOrBlank()) {
                AsyncImage(
                    model = playlist.coverUrl,
                    contentDescription = playlist.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.LibraryMusic,
                    contentDescription = null,
                    tint = Color.White,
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
                text = playlist.name,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${playlist.trackIds.size} ${if (playlist.trackIds.size == 1) "track" else "tracks"}",
                color = Color(0xFF8E8E93),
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
                    .clickable(onClick = onDelete),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete playlist",
                    tint = Color(0xFF8E8E93),
                    modifier = Modifier.size(18.dp),
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = Color(0xFF8E8E93),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun LibraryTrackRow(
    track: Track,
    cardColor: Color,
    borderColor: Color,
    wellColor: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(cardColor)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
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
                    tint = Color(0xFF8E8E93),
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
                color = Color.White,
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
                color = Color(0xFF8E8E93),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (track.durationMs > 0L) {
            Text(
                text = formatDuration(track.durationMs),
                color = Color(0xFF8E8E93),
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
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = "Play",
                tint = Color.White,
                modifier = Modifier.size(18.dp),
            )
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
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = cardColor,
        border = BorderStroke(1.dp, borderColor),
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
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
            Text(
                text = title,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = subtitle,
                color = Color(0xFF8E8E93),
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

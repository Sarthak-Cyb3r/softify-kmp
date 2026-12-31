package com.softify.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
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

private val StudioCanvas = Color(0xFF09090B)
private val StudioCard = Color(0xFF141418)
private val StudioElevated = Color(0xFF1D1D24)
private val StudioPill = Color(0xFF202028)
private val StudioTextPrimary = Color(0xFFF5F5F7)
private val StudioTextSecondary = Color(0xFF9A9AA3)
private val StudioTextMuted = Color(0xFF63636D)

private val LibraryTabs = listOf("All", "Liked", "Playlists", "History", "Queue")

private data class LibraryStatSpec(
    val tab: String,
    val label: String,
    val count: Int,
    val coverUrl: String?,
    val icon: ImageVector,
)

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
    val canvasColor = if (tokens.isGlass) tokens.background else StudioCanvas
    val cardColor = if (tokens.isGlass) tokens.card else StudioCard
    val hoverColor = if (tokens.isGlass) tokens.cardHover else StudioElevated
    val pillColor = if (tokens.isGlass) tokens.surfaceElevated else StudioPill

    var tab by remember { mutableStateOf("All") }
    var libraryQuery by remember { mutableStateOf("") }
    var newPlaylistName by remember { mutableStateOf("") }
    var showCreateBar by remember { mutableStateOf(false) }

    val allTracks = remember(likes, history, queue) {
        (likes + history + queue).distinctBy { it.id }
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
            showCreateBar = false
        }
    }

    val stats = remember(likes, playlists, history, queue) {
        listOf(
            LibraryStatSpec(
                tab = "Liked",
                label = "Liked",
                count = likes.size,
                coverUrl = likes.firstOrNull { !it.coverUrl.isNullOrBlank() }?.coverUrl,
                icon = Icons.Rounded.Favorite,
            ),
            LibraryStatSpec(
                tab = "Playlists",
                label = "Playlists",
                count = playlists.size,
                coverUrl = playlists.firstOrNull { !it.coverUrl.isNullOrBlank() }?.coverUrl,
                icon = Icons.Rounded.LibraryMusic,
            ),
            LibraryStatSpec(
                tab = "History",
                label = "History",
                count = history.size,
                coverUrl = history.firstOrNull { !it.coverUrl.isNullOrBlank() }?.coverUrl,
                icon = Icons.Rounded.History,
            ),
            LibraryStatSpec(
                tab = "Queue",
                label = "Queue",
                count = queue.size,
                coverUrl = queue.firstOrNull { !it.coverUrl.isNullOrBlank() }?.coverUrl,
                icon = Icons.Rounded.QueueMusic,
            ),
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(canvasColor)
            .padding(start = 28.dp, end = 28.dp, top = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Header + inline search pill on wide screens, stacked on narrow
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            if (maxWidth >= 680.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Library",
                        color = StudioTextPrimary,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.6).sp,
                    )
                    LibrarySearchPill(
                        value = libraryQuery,
                        onValueChange = { libraryQuery = it },
                        background = cardColor,
                        pillColor = pillColor,
                        modifier = Modifier.width(300.dp),
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Library",
                        color = StudioTextPrimary,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.6).sp,
                    )
                    LibrarySearchPill(
                        value = libraryQuery,
                        onValueChange = { libraryQuery = it },
                        background = cardColor,
                        pillColor = pillColor,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // Borderless segmented filter pills + quick actions on desktop
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LibraryTabs.forEach { name ->
                    val active = tab == name
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (active) StudioTextPrimary else pillColor)
                            .clickable { tab = name }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = name,
                            color = if (active) StudioCanvas else Color(0xFFDADAE0),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            Spacer(Modifier.width(12.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(pillColor)
                        .clickable {
                            showCreateBar = !showCreateBar
                            if (showCreateBar && tab != "Playlists" && tab != "All") {
                                tab = "Playlists"
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = StudioTextPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "New playlist",
                        color = StudioTextPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }

                if (tab != "Playlists" && filteredTracks.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(StudioTextPrimary)
                            .clickable { onPlayAll(filteredTracks, 0) }
                            .padding(horizontal = 15.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = StudioCanvas,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Play all",
                            color = StudioCanvas,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // Inline playlist creator bar (always visible on Playlists tab, toggleable from All)
        if (tab == "Playlists" || showCreateBar) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(cardColor)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(pillColor)
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (newPlaylistName.isEmpty()) {
                        Text(
                            text = "New playlist name...",
                            color = StudioTextMuted,
                            fontSize = 13.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = newPlaylistName,
                        onValueChange = { newPlaylistName = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = StudioTextPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        cursorBrush = SolidColor(StudioTextPrimary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { submitPlaylist() }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                val canCreate = newPlaylistName.isNotBlank()
                Box(
                    modifier = Modifier
                        .height(40.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (canCreate) StudioTextPrimary else pillColor)
                        .clickable(enabled = canCreate) { submitPlaylist() }
                        .padding(horizontal = 18.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Create",
                        color = if (canCreate) StudioCanvas else StudioTextMuted,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        when {
            tab == "All" -> {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                    contentPadding = PaddingValues(top = 2.dp, bottom = 32.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    // One sleek horizontal 4-column stat strip on desktop (2x2 below 640dp)
                    if (normalizedQuery.isEmpty()) {
                        item(key = "stat_strip") {
                            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                if (maxWidth >= 640.dp) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        stats.forEach { spec ->
                                            LibraryStatCard(
                                                spec = spec,
                                                cardColor = cardColor,
                                                hoverColor = hoverColor,
                                                onClick = { tab = spec.tab },
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                    }
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            stats.take(2).forEach { spec ->
                                                LibraryStatCard(
                                                    spec = spec,
                                                    cardColor = cardColor,
                                                    hoverColor = hoverColor,
                                                    onClick = { tab = spec.tab },
                                                    modifier = Modifier.weight(1f),
                                                )
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            stats.drop(2).forEach { spec ->
                                                LibraryStatCard(
                                                    spec = spec,
                                                    cardColor = cardColor,
                                                    hoverColor = hoverColor,
                                                    onClick = { tab = spec.tab },
                                                    modifier = Modifier.weight(1f),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Playlists grid preview
                    if (filteredPlaylists.isNotEmpty()) {
                        item(key = "all_playlists_section") {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Playlists",
                                        color = StudioTextPrimary,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = (-0.3).sp,
                                    )
                                    Text(
                                        text = "${filteredPlaylists.size}",
                                        color = StudioTextMuted,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        style = TextStyle(fontFeatureSettings = "tnum"),
                                    )
                                }
                                PlaylistGrid(
                                    playlists = filteredPlaylists,
                                    cardColor = cardColor,
                                    hoverColor = hoverColor,
                                    wellColor = pillColor,
                                    onOpen = onOpenPlaylist,
                                    onDelete = onDeletePlaylist,
                                )
                            }
                        }
                    }

                    // Clean borderless track list
                    if (filteredTracks.isNotEmpty()) {
                        item(key = "all_tracks_header") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (normalizedQuery.isNotEmpty()) "Matching tracks" else "All tracks",
                                    color = StudioTextPrimary,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.3).sp,
                                )
                                Text(
                                    text = "${filteredTracks.size}",
                                    color = StudioTextMuted,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                )
                            }
                        }
                        itemsIndexed(filteredTracks, key = { idx, t -> "all_${idx}_${t.id}" }) { idx, track ->
                            LibraryTrackRow(
                                track = track,
                                wellColor = cardColor,
                                hoverColor = hoverColor,
                                pillColor = pillColor,
                                onClick = { onPlayAll(filteredTracks, idx) },
                            )
                        }
                    } else if (filteredPlaylists.isEmpty()) {
                        item(key = "all_empty") {
                            LibraryEmptyState(
                                icon = if (normalizedQuery.isNotEmpty()) Icons.Rounded.Search else Icons.Rounded.LibraryMusic,
                                title = if (normalizedQuery.isNotEmpty()) "No matches found" else "Your library is quiet",
                                subtitle = if (normalizedQuery.isNotEmpty()) {
                                    "Nothing in your library matched \"$normalizedQuery\"."
                                } else {
                                    "Like songs, play tracks, or create a playlist to build your collection."
                                },
                                cardColor = cardColor,
                                wellColor = pillColor,
                            )
                        }
                    }
                }
            }

            tab == "Playlists" -> {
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
                        wellColor = pillColor,
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 32.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        item(key = "playlist_count") {
                            Text(
                                text = "${filteredPlaylists.size} ${if (filteredPlaylists.size == 1) "playlist" else "playlists"}",
                                color = StudioTextSecondary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                            )
                        }
                        item(key = "playlist_grid_full") {
                            PlaylistGrid(
                                playlists = filteredPlaylists,
                                cardColor = cardColor,
                                hoverColor = hoverColor,
                                wellColor = pillColor,
                                onOpen = onOpenPlaylist,
                                onDelete = onDeletePlaylist,
                            )
                        }
                    }
                }
            }

            else -> {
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
                            "Add tracks from Search or hit Play all to start listening.",
                        )
                    }
                    LibraryEmptyState(
                        icon = icon,
                        title = title,
                        subtitle = subtitle,
                        cardColor = cardColor,
                        wellColor = pillColor,
                    )
                } else {
                    val countLabel = when (tab) {
                        "Liked" -> "${filteredTracks.size} ${if (filteredTracks.size == 1) "liked track" else "liked tracks"}"
                        "History" -> "${filteredTracks.size} ${if (filteredTracks.size == 1) "recent track" else "recent tracks"}"
                        else -> "${filteredTracks.size} ${if (filteredTracks.size == 1) "queued track" else "queued tracks"}"
                    }
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        contentPadding = PaddingValues(bottom = 32.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        item(key = "tab_count") {
                            Text(
                                text = countLabel,
                                color = StudioTextSecondary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                                modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp),
                            )
                        }
                        itemsIndexed(filteredTracks, key = { idx, t -> "${tab}_${idx}_${t.id}" }) { idx, track ->
                            LibraryTrackRow(
                                track = track,
                                wellColor = cardColor,
                                hoverColor = hoverColor,
                                pillColor = pillColor,
                                onClick = { onPlayAll(filteredTracks, idx) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibrarySearchPill(
    value: String,
    onValueChange: (String) -> Unit,
    background: Color,
    pillColor: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(50))
            .background(background)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = StudioTextSecondary,
            modifier = Modifier.size(17.dp),
        )
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (value.isEmpty()) {
                Text(
                    text = "Filter library...",
                    color = StudioTextMuted,
                    fontSize = 13.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = StudioTextPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                ),
                cursorBrush = SolidColor(StudioTextPrimary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (value.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(pillColor)
                    .clickable { onValueChange("") },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear filter",
                    tint = Color(0xFFDADAE0),
                    modifier = Modifier.size(12.dp),
                )
            }
        }
    }
}

@Composable
private fun LibraryStatCard(
    spec: LibraryStatSpec,
    cardColor: Color,
    hoverColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()

    Box(
        modifier = modifier
            .height(96.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (hovered) hoverColor else cardColor)
            .hoverable(interaction)
            .clickable(onClick = onClick),
    ) {
        // Subtle peeking tilted cover art
        val peekShape = RoundedCornerShape(10.dp)
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 10.dp, y = 12.dp)
                .size(56.dp)
                .graphicsLayer { rotationZ = 10f }
                .shadow(
                    elevation = 8.dp,
                    shape = peekShape,
                    ambientColor = Color(0x88000000),
                    spotColor = Color(0x88000000),
                )
                .clip(peekShape)
                .background(Color(0xFF202028)),
            contentAlignment = Alignment.Center,
        ) {
            if (!spec.coverUrl.isNullOrBlank()) {
                AsyncImage(
                    model = spec.coverUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = 0.88f,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = spec.icon,
                    contentDescription = null,
                    tint = Color(0x38FFFFFF),
                    modifier = Modifier.size(24.dp),
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = spec.label,
                color = StudioTextSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = spec.count.toString(),
                color = StudioTextPrimary,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.8).sp,
                style = TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun PlaylistGrid(
    playlists: List<Playlist>,
    cardColor: Color,
    hoverColor: Color,
    wellColor: Color,
    onOpen: (Playlist) -> Unit,
    onDelete: (Playlist) -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val columns = when {
            maxWidth >= 960.dp -> 4
            maxWidth >= 640.dp -> 3
            else -> 2
        }
        val rows = remember(playlists, columns) { playlists.chunked(columns) }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            rows.forEach { rowPlaylists ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    rowPlaylists.forEach { playlist ->
                        PlaylistCard(
                            playlist = playlist,
                            cardColor = cardColor,
                            hoverColor = hoverColor,
                            wellColor = wellColor,
                            onOpen = { onOpen(playlist) },
                            onDelete = { onDelete(playlist) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(columns - rowPlaylists.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistCard(
    playlist: Playlist,
    cardColor: Color,
    hoverColor: Color,
    wellColor: Color,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (hovered) hoverColor else cardColor)
            .hoverable(interaction)
            .clickable(onClick = onOpen)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.1f)
                .clip(RoundedCornerShape(12.dp))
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
                    tint = StudioTextSecondary,
                    modifier = Modifier.size(34.dp),
                )
            }
            if (hovered) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color(0xB809090B))
                        .clickable(onClick = onDelete),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete playlist",
                        tint = StudioTextPrimary,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = playlist.name,
                color = StudioTextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${playlist.trackIds.size} ${if (playlist.trackIds.size == 1) "track" else "tracks"}",
                color = StudioTextSecondary,
                fontSize = 12.sp,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
        }
    }
}

@Composable
private fun LibraryTrackRow(
    track: Track,
    wellColor: Color,
    hoverColor: Color,
    pillColor: Color,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (hovered) hoverColor else Color.Transparent)
            .hoverable(interaction)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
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
                    tint = StudioTextMuted,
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
                color = StudioTextPrimary,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = listOfNotNull(
                    track.artist,
                    track.album?.takeIf { it.isNotBlank() },
                ).joinToString(" · "),
                color = StudioTextSecondary,
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (track.durationMs > 0L) {
            Text(
                text = formatDuration(track.durationMs),
                color = StudioTextMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                style = TextStyle(fontFeatureSettings = "tnum"),
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        }
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(if (hovered) StudioTextPrimary else pillColor)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = "Play",
                tint = if (hovered) StudioCanvas else StudioTextPrimary,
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
    wellColor: Color,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(cardColor)
            .padding(horizontal = 24.dp, vertical = 34.dp),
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
                tint = StudioTextPrimary,
                modifier = Modifier.size(22.dp),
            )
        }
        Text(
            text = title,
            color = StudioTextPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = subtitle,
            color = StudioTextSecondary,
            fontSize = 13.sp,
        )
    }
}

private fun formatDuration(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}

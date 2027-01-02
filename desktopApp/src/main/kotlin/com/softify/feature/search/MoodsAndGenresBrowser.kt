package com.softify.feature.search

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.softify.core.model.Track
import com.softify.data.search.YtmCategoryShelf
import com.softify.data.search.YtmMoodCategory
import com.softify.data.search.YtmMoodSection
import com.softify.data.search.YtmPlaylistCard
import kotlinx.coroutines.launch

private val MoodCardBg = Color(0xFF16161B)
private val MoodTextPrimary = Color(0xFFF5F5F7)
private val MoodTextSecondary = Color(0xFF9A9AA3)

/**
 * Live YouTube Music Moods & Moments + Genres browser (matching Mochy's Search tab):
 * Pulls real categories from `FEmusic_moods_and_genres` and opens live playlist shelves
 * and playable tracks when tapped.
 */
@Composable
fun MoodsAndGenresBrowser(
    sections: List<YtmMoodSection>,
    onFetchShelves: suspend (YtmMoodCategory) -> List<YtmCategoryShelf>,
    onFetchPlaylistTracks: suspend (String) -> List<Track>,
    onPlayTracks: (List<Track>, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    var selectedCategory by remember { mutableStateOf<YtmMoodCategory?>(null) }
    var shelves by remember { mutableStateOf<List<YtmCategoryShelf>>(emptyList()) }
    var loadingShelves by remember { mutableStateOf(false) }
    var selectedPlaylist by remember { mutableStateOf<YtmPlaylistCard?>(null) }
    var playlistTracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    var loadingTracks by remember { mutableStateOf(false) }

    LaunchedEffect(selectedCategory) {
        val cat = selectedCategory ?: return@LaunchedEffect
        loadingShelves = true
        try {
            shelves = runCatching { onFetchShelves(cat) }.getOrDefault(emptyList())
        } finally {
            loadingShelves = false
        }
    }
    LaunchedEffect(selectedPlaylist?.browseId) {
        val card = selectedPlaylist ?: return@LaunchedEffect
        loadingTracks = true
        try {
            playlistTracks = runCatching { onFetchPlaylistTracks(card.browseId) }.getOrDefault(emptyList())
        } finally {
            loadingTracks = false
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        val activePlaylist = selectedPlaylist
        val activeCat = selectedCategory

        if (activePlaylist != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                BackPill { selectedPlaylist = null; playlistTracks = emptyList() }
                Column(modifier = Modifier.weight(1f)) {
                    Text(activePlaylist.title, color = MoodTextPrimary, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(activePlaylist.subtitle, color = MoodTextSecondary, fontSize = 12.sp, maxLines = 1)
                }
                if (playlistTracks.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFFFFFFFF))
                            .clickable { onPlayTracks(playlistTracks, 0) }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Text("Play all", color = Color(0xFF000000), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
            if (loadingTracks) {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(26.dp))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    playlistTracks.forEachIndexed { idx, track ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MoodCardBg)
                                .clickable { onPlayTracks(playlistTracks, idx) }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF23232C)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (!track.coverUrl.isNullOrBlank()) {
                                    AsyncImage(track.coverUrl, track.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                } else {
                                    Icon(Icons.Rounded.MusicNote, null, tint = MoodTextSecondary, modifier = Modifier.size(18.dp))
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(track.title, color = MoodTextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(track.artist, color = MoodTextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        } else if (activeCat != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                BackPill { selectedCategory = null; shelves = emptyList() }
                Box(
                    Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(Color(activeCat.stripeColorArgb.toInt())),
                )
                Text(activeCat.title, color = MoodTextPrimary, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            }
            if (loadingShelves) {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(26.dp))
                }
            } else {
                shelves.forEach { shelf ->
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(shelf.title, color = MoodTextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(end = 12.dp),
                        ) {
                            items(shelf.playlists, key = { it.browseId + it.title }) { card ->
                                Column(
                                    modifier = Modifier
                                        .width(148.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(MoodCardBg)
                                        .clickable {
                                            playlistTracks = emptyList()
                                            selectedPlaylist = card
                                        }
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(
                                        modifier = Modifier.size(128.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF23232C)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (!card.coverUrl.isNullOrBlank()) {
                                            AsyncImage(card.coverUrl, card.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                        } else {
                                            Icon(Icons.Rounded.MusicNote, null, tint = MoodTextSecondary)
                                        }
                                    }
                                    Text(card.title, color = MoodTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(card.subtitle, color = MoodTextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        } else if (sections.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                Text("Loading YouTube Music moods & genres…", color = MoodTextSecondary, fontSize = 13.sp)
            }
        } else {
            sections.forEach { section ->
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = section.title,
                        color = MoodTextPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    // Responsive 3-column colored left-stripe grid (exact YouTube Music / Mochy look)
                    section.items.chunked(3).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            rowItems.forEach { item ->
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MoodCardBg)
                                        .clickable { selectedCategory = item },
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(6.dp)
                                            .fillMaxHeight()
                                            .background(Color(item.stripeColorArgb.toInt())),
                                    )
                                    Text(
                                        text = item.title,
                                        color = MoodTextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 12.dp),
                                    )
                                }
                            }
                            repeat(3 - rowItems.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BackPill(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(MoodCardBg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", tint = MoodTextPrimary, modifier = Modifier.size(18.dp))
    }
}

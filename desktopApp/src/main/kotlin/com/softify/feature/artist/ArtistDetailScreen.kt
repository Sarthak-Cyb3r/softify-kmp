package com.softify.feature.artist

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.softify.core.design.SoftifyTokens
import com.softify.core.model.Track

@Composable
fun ArtistDetailScreen(
    artistName: String,
    tracks: List<Track>,
    heroImageUrl: String? = tracks.firstOrNull()?.coverUrl,
    onBack: () -> Unit,
    onPlayAll: (List<Track>, Int) -> Unit,
) {
    val tokens = SoftifyTokens.current
    Column(
        modifier = Modifier.fillMaxSize().background(tokens.background),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color(0xFF281822), tokens.background)))
                .padding(24.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White)
                }
                Box(
                    modifier = Modifier.size(78.dp).clip(CircleShape).background(tokens.surfaceElevated),
                ) {
                    if (!heroImageUrl.isNullOrBlank()) {
                        AsyncImage(com.softify.data.artwork.SpotifyArtworkUrls.toThumbnailUrl(heroImageUrl), artistName, contentScale = ContentScale.Crop, modifier = Modifier.size(78.dp))
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text("ARTIST", color = tokens.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text(artistName, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${tracks.size} tracks", color = tokens.textSecondary, fontSize = 12.sp)
                }
                if (tracks.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White)
                            .clickable { onPlayAll(tracks, 0) }
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, tint = Color.Black, modifier = Modifier.size(18.dp))
                        Text("Play", color = Color.Black, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(tracks) { idx, track ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(tokens.card)
                        .clickable { onPlayAll(tracks, idx) }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("${idx + 1}", color = tokens.textMuted, fontSize = 12.sp, modifier = Modifier.width(24.dp))
                    Box(modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)).background(tokens.surfaceElevated)) {
                        if (!track.coverUrl.isNullOrBlank()) {
                            AsyncImage(com.softify.data.artwork.SpotifyArtworkUrls.toThumbnailUrl(track.coverUrl), track.title, contentScale = ContentScale.Crop, modifier = Modifier.size(44.dp))
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(track.title, color = tokens.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(track.album ?: track.artist, color = tokens.textSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

package com.softify.feature.home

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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.softify.core.model.Track

private val MochyCanvas = Color(0xFF0A0A0A)
private val MochyCard = Color(0xFF161616)
private val MochyPill = Color(0xFF1E1E1E)
private val MochyBorder = Color(0xFF262626)
private val MochyTextPrimary = Color(0xFFFFFFFF)
private val MochyTextSecondary = Color(0xFF8E8E93)
private val MochyLiveGreen = Color(0xFF4ADE80)
private val MochyHeroCrimson = Color(0xFF8B1A2B)
private val MochyHeroDeep = Color(0xFF26080E)
private val MochyTranslucentPill = Color(0x1FFFFFFF)

private val HomeMoods = listOf(
    "Workout",
    "Focus",
    "Commute",
    "Party",
    "Romance",
    "Chill",
    "Energize",
    "Sleep",
)

private data class ArtistCluster(
    val artist: String,
    val primaryCoverUrl: String?,
    val collageUrls: List<String?>,
)

@Composable
fun HomeScreen(
    recentTracks: List<Track>,
    selectedMood: String,
    onSelectMood: (String) -> Unit,
    onPlayTrack: (Track) -> Unit,
    onOpenAudioLab: () -> Unit = {},
    onOpenWrapped: () -> Unit = {},
    onTrackMenu: (Track) -> Unit = {},
    onOpenArtist: (String) -> Unit = {},
) {
    val uniqueRecent = remember(recentTracks) { recentTracks.distinctBy { it.id } }
    val heroTrack = uniqueRecent.firstOrNull()

    val recommendedColumns = remember(uniqueRecent) {
        if (uniqueRecent.isEmpty()) {
            emptyList()
        } else {
            val base = if (uniqueRecent.size > 3) uniqueRecent.drop(1) + uniqueRecent.first() else uniqueRecent
            base.take(18).chunked(3)
        }
    }

    val artistClusters = remember(uniqueRecent) {
        if (uniqueRecent.isEmpty()) {
            emptyList()
        } else {
            val grouped = uniqueRecent.groupBy { primaryArtistName(it.artist) }
            val fallbackCovers = uniqueRecent.mapNotNull { it.coverUrl }.distinct()
            grouped.entries.take(10).map { (artist, tracks) ->
                val ownCovers = tracks.mapNotNull { it.coverUrl }.distinct()
                val collage = (ownCovers + fallbackCovers.filter { it !in ownCovers })
                    .take(4)
                    .let { list ->
                        if (list.size < 4) list + List(4 - list.size) { null } else list
                    }
                ArtistCluster(
                    artist = artist,
                    primaryCoverUrl = tracks.firstOrNull { !it.coverUrl.isNullOrBlank() }?.coverUrl,
                    collageUrls = collage,
                )
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MochyCanvas),
        contentPadding = PaddingValues(horizontal = 28.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(26.dp),
    ) {
        // Header row: Bold "Home" + compact mood pills
        item(key = "header") {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    text = "Home",
                    color = MochyTextPrimary,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HomeMoods.forEach { mood ->
                        val active = mood == selectedMood
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (active) MochyTextPrimary else MochyPill)
                                .border(
                                    width = 1.dp,
                                    color = if (active) MochyTextPrimary else Color(0xFF282828),
                                    shape = RoundedCornerShape(50),
                                )
                                .clickable { onSelectMood(if (active) "All" else mood) }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = mood,
                                color = if (active) MochyCanvas else Color(0xFFE5E5E5),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        // Hero Recommendation Card
        item(key = "hero") {
            if (heroTrack != null) {
                HeroRecommendationCard(
                    track = heroTrack,
                    onClick = { onPlayTrack(heroTrack) },
                    onViewClick = { onPlayTrack(heroTrack) },
                )
            } else {
                WelcomeHeroCard(
                    onExploreClick = { onSelectMood("Chill") },
                )
            }
        }

        // Recently Played carousel
        if (uniqueRecent.isNotEmpty()) {
            item(key = "recently_played") {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    SectionChevronHeader(title = "Recently Played")
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(uniqueRecent.take(18), key = { "recent_${it.id}" }) { track ->
                            RecentlyPlayedCard(
                                track = track,
                                onClick = { onPlayTrack(track) },
                            )
                        }
                    }
                }
            }
        }

        // FOR YOU / Recommended for you (paged 3-row track list columns)
        if (recommendedColumns.isNotEmpty()) {
            item(key = "recommended") {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "FOR YOU",
                            color = MochyTextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.2.sp,
                        )
                        Text(
                            text = "Recommended for you",
                            color = MochyTextPrimary,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.3).sp,
                        )
                    }
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        items(recommendedColumns.size, key = { "rec_col_$it" }) { index ->
                            val columnTracks = recommendedColumns[index]
                            Column(
                                modifier = Modifier.width(326.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                columnTracks.forEach { track ->
                                    RecommendedTrackRow(
                                        track = track,
                                        onPlay = { onPlayTrack(track) },
                                        onMenu = { onTrackMenu(track) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Artist List bento cards
        if (artistClusters.isNotEmpty()) {
            item(key = "artist_list") {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(
                        text = "Artist List",
                        color = MochyTextPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp,
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(artistClusters, key = { "artist_${it.artist}" }) { cluster ->
                            ArtistBentoCard(
                                cluster = cluster,
                                onClick = { onOpenArtist(cluster.artist) },
                            )
                        }
                    }
                }
            }
        }

        // Audio Lab quick-access bento tile
        item(key = "audio_lab_tile") {
            AudioLabQuickTile(onClick = onOpenAudioLab)
        }
    }
}

@Composable
private fun HeroRecommendationCard(
    track: Track,
    onClick: () -> Unit,
    onViewClick: () -> Unit,
) {
    val primaryArtist = remember(track.artist) { primaryArtistName(track.artist) }
    val shape = RoundedCornerShape(22.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(232.dp)
            .clip(shape)
            .background(Color(0xFF100A0B))
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            MochyHeroCrimson.copy(alpha = 0.88f),
                            MochyHeroDeep.copy(alpha = 0.92f),
                            Color(0xFF0A0A0A),
                        ),
                        center = Offset(size.width * 0.72f, size.height * 0.42f),
                        radius = size.width * 0.68f,
                    ),
                )
            }
            .border(1.dp, Color(0xFF2B1B1E), shape)
            .clickable { onClick() },
    ) {
        // Right/center cover artwork
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 26.dp)
                .size(180.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF1E1416))
                .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(16.dp)),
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
                    tint = Color(0x88FFFFFF),
                    modifier = Modifier.size(56.dp),
                )
            }
        }

        // Bottom-left darkening scrim for crisp readability
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0xD90A0A0A),
                            0.52f to Color(0x9912080A),
                            1.0f to Color.Transparent,
                        ),
                    ),
                ),
        )

        // Bottom-left editorial copy + "View →" pill
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(0.64f)
                .padding(start = 24.dp, bottom = 22.dp, top = 22.dp, end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "BECAUSE YOU LISTEN TO ${primaryArtist.uppercase()}",
                color = Color(0xCCFFFFFF),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.1.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = track.title,
                color = MochyTextPrimary,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 30.sp,
                letterSpacing = (-0.5).sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = buildString {
                    append(track.artist)
                    if (!track.album.isNullOrBlank()) {
                        append(" • ")
                        append(track.album)
                    }
                },
                color = Color(0xB3E5E5E5),
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            HeroViewPill(
                label = "View",
                onClick = onViewClick,
            )
        }
    }
}

@Composable
private fun WelcomeHeroCard(
    onExploreClick: () -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(216.dp)
            .clip(shape)
            .background(Color(0xFF100A0B))
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            MochyHeroCrimson.copy(alpha = 0.78f),
                            MochyHeroDeep.copy(alpha = 0.90f),
                            Color(0xFF0A0A0A),
                        ),
                        center = Offset(size.width * 0.78f, size.height * 0.45f),
                        radius = size.width * 0.65f,
                    ),
                )
            }
            .border(1.dp, Color(0xFF2B1B1E), shape)
            .clickable { onExploreClick() },
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 36.dp)
                .size(132.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(Color(0x1FFFFFFF))
                .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(28.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = Color(0xE6FFFFFF),
                modifier = Modifier.size(64.dp),
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(0.68f)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "BECAUSE YOU'RE HERE",
                color = Color(0xCCFFFFFF),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.1.sp,
            )
            Text(
                text = "Start your next session",
                color = MochyTextPrimary,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 30.sp,
                letterSpacing = (-0.5).sp,
                maxLines = 2,
            )
            Text(
                text = "Pick a mood pill above or search to stream lossless FLAC, 320 kbps AAC, or YouTube Music.",
                color = Color(0xB3E5E5E5),
                fontSize = 13.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            HeroViewPill(
                label = "View",
                onClick = onExploreClick,
            )
        }
    }
}

@Composable
private fun HeroViewPill(
    label: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(MochyTranslucentPill)
            .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(50))
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = label,
            color = MochyTextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
            contentDescription = null,
            tint = MochyTextPrimary,
            modifier = Modifier.size(15.dp),
        )
    }
}

@Composable
private fun SectionChevronHeader(title: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = title,
            color = MochyTextPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.3).sp,
        )
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MochyTextSecondary,
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun RecentlyPlayedCard(
    track: Track,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(148.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(148.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MochyCard)
                .border(1.dp, Color(0xFF202020), RoundedCornerShape(14.dp)),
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
                    tint = Color(0xFF5A5A60),
                    modifier = Modifier.size(36.dp),
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = track.title,
                color = MochyTextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = track.artist,
                color = MochyTextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RecommendedTrackRow(
    track: Track,
    onPlay: () -> Unit,
    onMenu: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF111111))
            .clickable { onPlay() }
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MochyCard),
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
                    tint = Color(0xFF5A5A60),
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = track.title,
                color = MochyTextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = track.artist,
                color = MochyTextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .clickable { onMenu() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.MoreHoriz,
                contentDescription = "Track options",
                tint = MochyTextSecondary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun ArtistBentoCard(
    cluster: ArtistCluster,
    onClick: () -> Unit,
) {
    val initial = cluster.artist.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    val shape = RoundedCornerShape(20.dp)

    Column(
        modifier = Modifier
            .width(206.dp)
            .clip(shape)
            .background(MochyCard)
            .border(1.dp, MochyBorder, shape)
            .clickable { onClick() }
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF262626))
                    .border(1.dp, Color(0xFF333333), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (!cluster.primaryCoverUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = cluster.primaryCoverUrl,
                        contentDescription = cluster.artist,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(
                        text = initial,
                        color = MochyTextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = "Similar to",
                    color = MochyTextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
                Text(
                    text = cluster.artist,
                    color = MochyTextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // 2x2 mini thumbnail collage
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MiniCollageCell(url = cluster.collageUrls.getOrNull(0), modifier = Modifier.weight(1f))
                MiniCollageCell(url = cluster.collageUrls.getOrNull(1), modifier = Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MiniCollageCell(url = cluster.collageUrls.getOrNull(2), modifier = Modifier.weight(1f))
                MiniCollageCell(url = cluster.collageUrls.getOrNull(3), modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun MiniCollageCell(
    url: String?,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(68.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF222222)),
        contentAlignment = Alignment.Center,
    ) {
        if (!url.isNullOrBlank()) {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = Color(0xFF4A4A50),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun AudioLabQuickTile(
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(88.dp)
            .clip(shape)
            .background(MochyCard)
            .border(1.dp, MochyBorder, shape)
            .clickable { onClick() }
            .padding(horizontal = 22.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(
                text = "Audio Lab",
                color = MochyTextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(MochyLiveGreen),
                )
                Text(
                    text = "LIVE • EQUALIZER, 8D, REVERB & FLAC",
                    color = MochyLiveGreen,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Minimal wireframe EQ bars accent
            Row(
                modifier = Modifier.height(34.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                val heights = listOf(0.42f, 0.85f, 0.58f, 1.0f, 0.65f, 0.48f)
                heights.forEachIndexed { idx, fraction ->
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .fillMaxHeight(fraction)
                            .clip(RoundedCornerShape(50))
                            .background(if (idx == 3) MochyLiveGreen.copy(alpha = 0.8f) else Color(0xFF333338)),
                    )
                }
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "Open Audio Lab",
                tint = MochyTextSecondary,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

private fun primaryArtistName(raw: String): String {
    val cleaned = raw
        .split(",", "•", "feat.", "Feat.", "ft.", "Ft.", "&")
        .firstOrNull()
        ?.trim()
    return if (!cleaned.isNullOrBlank()) cleaned else raw.trim().ifBlank { "Artist" }
}

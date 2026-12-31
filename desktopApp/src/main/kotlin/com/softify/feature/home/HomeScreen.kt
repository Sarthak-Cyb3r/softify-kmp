package com.softify.feature.home

import androidx.compose.foundation.background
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.softify.core.model.Track

private val MochyCanvas = Color(0xFF000000)
private val MochySurface = Color(0xFF141416)
private val MochyPill = Color(0xFF1C1C1E)
private val MochyTextPrimary = Color(0xFFFFFFFF)
private val MochyTextSecondary = Color(0xFF8E8E93)
private val MochyLiveGreen = Color(0xFF4ADE80)
private val MochyHeroCrimson = Color(0xFF7A1D24)
private val MochyHeroWarm = Color(0xFF3E3533)
private val MochyFrostedPill = Color(0x28FFFFFF)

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
    recommendedTracks: List<Track> = emptyList(),
    isLoadingRecommendations: Boolean = false,
) {
    val uniqueRecent = remember(recentTracks) { recentTracks.distinctBy { it.id } }
    val heroTrack = if (selectedMood != "All" && recommendedTracks.isNotEmpty()) {
        recommendedTracks.first()
    } else {
        uniqueRecent.firstOrNull() ?: recommendedTracks.firstOrNull()
    }

    val recommendedColumns = remember(uniqueRecent, recommendedTracks) {
        val source = when {
            recommendedTracks.isNotEmpty() -> recommendedTracks.distinctBy { it.id }
            uniqueRecent.size > 3 -> uniqueRecent.drop(1) + uniqueRecent.first()
            else -> uniqueRecent
        }
        source.take(18).chunked(3)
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
        contentPadding = PaddingValues(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(26.dp),
    ) {
        // Seamless edge-to-edge top hero wash dissolving softly into pure #000000
        item(key = "hero") {
            SeamlessHeroSection(
                heroTrack = heroTrack,
                selectedMood = selectedMood,
                onSelectMood = onSelectMood,
                onPlayHero = {
                    if (heroTrack != null) onPlayTrack(heroTrack) else onSelectMood("Chill")
                },
            )
        }

        // Recently Played horizontal shelf of borderless 152.dp rounded-16.dp cover cards
        if (uniqueRecent.isNotEmpty()) {
            item(key = "recently_played") {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(modifier = Modifier.padding(horizontal = 24.dp)) {
                        SectionChevronHeader(title = "Recently Played")
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 24.dp),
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

        // FOR YOU / Recommended for you — completely borderless track rows
        if (recommendedColumns.isNotEmpty()) {
            item(key = "recommended") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(
                        modifier = Modifier.padding(horizontal = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = if (selectedMood != "All") "FOR YOU · ${selectedMood.uppercase()}" else "FOR YOU",
                            color = MochyTextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.2.sp,
                        )
                        Text(
                            text = when {
                                isLoadingRecommendations -> "Refreshing recommendations..."
                                selectedMood != "All" -> "$selectedMood picks"
                                else -> "Recommended for you"
                            },
                            color = MochyTextPrimary,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.4).sp,
                        )
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        items(recommendedColumns.size, key = { "rec_col_$it" }) { index ->
                            val columnTracks = recommendedColumns[index]
                            Column(
                                modifier = Modifier.width(340.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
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

        // Artist List borderless tonal cards
        if (artistClusters.isNotEmpty()) {
            item(key = "artist_list") {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(
                        text = "Artist List",
                        color = MochyTextPrimary,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.4).sp,
                        modifier = Modifier.padding(horizontal = 24.dp),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 24.dp),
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

        // Audio Lab quick-access borderless tonal tile
        item(key = "audio_lab_tile") {
            Box(modifier = Modifier.padding(horizontal = 24.dp)) {
                AudioLabQuickTile(onClick = onOpenAudioLab)
            }
        }
    }
}

@Composable
private fun SeamlessHeroSection(
    heroTrack: Track?,
    selectedMood: String,
    onSelectMood: (String) -> Unit,
    onPlayHero: () -> Unit,
) {
    val primaryArtist = remember(heroTrack?.artist) {
        heroTrack?.artist?.let { primaryArtistName(it) } ?: "Softify"
    }
    val heroCoverUrl = heroTrack?.coverUrl?.takeIf { it.isNotBlank() }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(312.dp)
            .background(MochyCanvas)
            .drawBehind {
                // Soft ambient wash dissolving smoothly into pure #000000
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            MochyHeroCrimson.copy(alpha = 0.62f),
                            MochyHeroWarm.copy(alpha = 0.36f),
                            Color(0xFF000000),
                        ),
                        center = Offset(size.width * 0.56f, size.height * 0.30f),
                        radius = size.width * 0.72f,
                    ),
                )
            }
            .clickable(onClick = onPlayHero),
    ) {
        // Subtle full-bleed artwork backdrop when available
        if (heroCoverUrl != null) {
            AsyncImage(
                model = heroCoverUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.24f,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Vertical dissolve into pure #000000 at bottom + light top readability fade
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0x4D000000),
                            0.35f to Color(0x18000000),
                            0.68f to Color(0xB8000000),
                            1.0f to MochyCanvas,
                        ),
                    ),
                ),
        )

        // Centered/right focal cover art floating softly above the dissolve
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 36.dp, top = 26.dp, bottom = 18.dp)
                .size(192.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0x33141416)),
            contentAlignment = Alignment.Center,
        ) {
            if (heroCoverUrl != null) {
                AsyncImage(
                    model = heroCoverUrl,
                    contentDescription = heroTrack?.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = Color(0xCCFFFFFF),
                    modifier = Modifier.size(64.dp),
                )
            }
        }

        // Bottom-left vignette so hero copy pops effortlessly without a card box
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0xCC000000),
                            0.46f to Color(0x66000000),
                            1.0f to Color.Transparent,
                        ),
                    ),
                ),
        )

        // Compact borderless mood pills sitting cleanly at top edge
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            HomeMoods.forEach { mood ->
                val active = mood == selectedMood
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (active) MochyTextPrimary else Color(0xB31C1C1E))
                        .clickable { onSelectMood(if (active) "All" else mood) }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = mood,
                        color = if (active) MochyCanvas else Color(0xFFE5E5EA),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }
        }

        // Hero editorial copy + frosted #FFFFFF28 "View →" pill directly over wash
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(0.68f)
                .padding(start = 24.dp, end = 16.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (heroTrack != null) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = Color(0xB8FFFFFF), fontWeight = FontWeight.Normal)) {
                            append("Because you listen to ")
                        }
                        withStyle(SpanStyle(color = Color(0xE6FFFFFF), fontWeight = FontWeight.SemiBold)) {
                            append(primaryArtist)
                        }
                    },
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = heroTrack.title,
                    color = MochyTextPrimary,
                    fontSize = 31.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 35.sp,
                    letterSpacing = (-0.7).sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Text(
                    text = "Because you're here",
                    color = Color(0xB8FFFFFF),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Normal,
                    maxLines = 1,
                )
                Text(
                    text = "Start your next session",
                    color = MochyTextPrimary,
                    fontSize = 31.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 35.sp,
                    letterSpacing = (-0.7).sp,
                    maxLines = 2,
                )
            }

            Spacer(Modifier.height(6.dp))

            // Frosted #FFFFFF28 borderless "View →" pill
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(MochyFrostedPill)
                    .clickable(onClick = onPlayHero)
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "View",
                    color = MochyTextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = MochyTextPrimary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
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
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.4).sp,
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
            .width(152.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(bottom = 2.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(152.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MochySurface),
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
                    modifier = Modifier.size(38.dp),
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
                fontSize = 13.sp,
                fontWeight = FontWeight.Normal,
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
            .clickable { onPlay() }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MochySurface),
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
                    modifier = Modifier.size(22.dp),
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
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = track.artist,
                color = MochyTextSecondary,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(MochyPill)
                .clickable { onMenu() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.MoreHoriz,
                contentDescription = "Track options",
                tint = Color(0xFFD1D1D6),
                modifier = Modifier.size(18.dp),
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
            .background(MochySurface)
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
                    .background(Color(0xFF242426)),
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

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
            .background(Color(0xFF1F1F22)),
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
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(84.dp)
            .clip(shape)
            .background(MochySurface)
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
            Row(
                modifier = Modifier.height(32.dp),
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
                            .background(if (idx == 3) MochyLiveGreen.copy(alpha = 0.85f) else Color(0xFF333338)),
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

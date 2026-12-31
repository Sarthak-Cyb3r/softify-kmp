package com.softify.feature.home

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
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.softify.core.model.Track

private val StudioCanvas = Color(0xFF09090B)
private val StudioCard = Color(0xFF141418)
private val StudioElevated = Color(0xFF1D1D24)
private val StudioMoodPill = Color(0xFF16161C)
private val StudioMenuBg = Color(0xFF1A1A22)
private val StudioTextPrimary = Color(0xFFF5F5F7)
private val StudioTextSecondary = Color(0xFF9A9AA3)
private val StudioTextMuted = Color(0xFF63636D)
private val StudioLiveGreen = Color(0xFF4ADE80)
private val StudioFrostedPill = Color(0x28FFFFFF)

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

private data class HomeArtistItem(
    val artist: String,
    val coverUrl: String?,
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

    // Prefer a discovery track so the hero doesn't lazily duplicate Recently Played #1
    val heroTrack = remember(uniqueRecent, recommendedTracks) {
        val recentFirstId = uniqueRecent.firstOrNull()?.id
        recommendedTracks.firstOrNull { it.id != recentFirstId }
            ?: uniqueRecent.firstOrNull()
            ?: recommendedTracks.firstOrNull()
    }

    val recommendedItems = remember(uniqueRecent, recommendedTracks, heroTrack?.id) {
        val source = when {
            recommendedTracks.isNotEmpty() -> recommendedTracks.distinctBy { it.id }
            uniqueRecent.size > 2 -> uniqueRecent.drop(1) + uniqueRecent.first()
            else -> uniqueRecent
        }
        val withoutHero = source.filter { it.id != heroTrack?.id }
        (withoutHero.ifEmpty { source }).take(18)
    }

    val artists = remember(uniqueRecent, recommendedTracks) {
        val pool = (uniqueRecent + recommendedTracks).distinctBy { it.id }
        pool.groupBy { primaryArtistName(it.artist) }
            .entries
            .take(16)
            .map { (artist, tracks) ->
                HomeArtistItem(
                    artist = artist,
                    coverUrl = tracks.firstOrNull { !it.coverUrl.isNullOrBlank() }?.coverUrl,
                )
            }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioCanvas),
        contentPadding = PaddingValues(bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        // Mood pill strip in normal page flow
        item(key = "mood_strip") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(start = 28.dp, end = 28.dp, top = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HomeMoods.forEach { mood ->
                    val active = mood == selectedMood
                    val interaction = remember { MutableInteractionSource() }
                    val hovered by interaction.collectIsHoveredAsState()
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(
                                when {
                                    active -> StudioTextPrimary
                                    hovered -> StudioElevated
                                    else -> StudioMoodPill
                                },
                            )
                            .hoverable(interaction)
                            .clickable { onSelectMood(if (active) "All" else mood) }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = mood,
                            color = if (active) StudioCanvas else Color(0xFFDADAE0),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // Compact, cohesive Featured Hero banner (196.dp tall, rounded-22.dp)
        item(key = "hero") {
            FeaturedHeroBanner(
                heroTrack = heroTrack,
                selectedMood = selectedMood,
                onPlayHero = {
                    if (heroTrack != null) onPlayTrack(heroTrack) else onSelectMood("Chill")
                },
                onViewArtist = { artist -> onOpenArtist(artist) },
                modifier = Modifier.padding(horizontal = 28.dp),
            )
        }

        // Recently Played horizontal shelf
        if (uniqueRecent.isNotEmpty()) {
            item(key = "recently_played") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(modifier = Modifier.padding(horizontal = 28.dp)) {
                        SectionHeader(title = "Recently Played", showChevron = true)
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 28.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        items(uniqueRecent.take(20), key = { "recent_${it.id}" }) { track ->
                            RecentlyPlayedCard(
                                track = track,
                                onClick = { onPlayTrack(track) },
                            )
                        }
                    }
                }
            }
        }

        // Recommended for you — compact Apple Music-style 2/3-column grid visible above the fold
        if (recommendedItems.isNotEmpty() || isLoadingRecommendations) {
            item(key = "recommended") {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (selectedMood != "All") "FOR YOU · ${selectedMood.uppercase()}" else "FOR YOU",
                            color = StudioTextMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.1.sp,
                        )
                        Text(
                            text = when {
                                isLoadingRecommendations && recommendedItems.isEmpty() -> "Refreshing recommendations..."
                                selectedMood != "All" -> "$selectedMood picks"
                                else -> "Recommended for you"
                            },
                            color = StudioTextPrimary,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.4).sp,
                        )
                    }

                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val columns = when {
                            maxWidth >= 1080.dp -> 3
                            maxWidth >= 600.dp -> 2
                            else -> 1
                        }
                        val rows = remember(recommendedItems, columns) {
                            recommendedItems.take(if (columns == 3) 12 else 10).chunked(columns)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            rows.forEach { rowTracks ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    rowTracks.forEach { track ->
                                        RecommendedTrackTile(
                                            track = track,
                                            onPlay = { onPlayTrack(track) },
                                            onMenu = { onTrackMenu(track) },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    repeat(columns - rowTracks.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Circular 88.dp Artists row
        if (artists.isNotEmpty()) {
            item(key = "artists") {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(modifier = Modifier.padding(horizontal = 28.dp)) {
                        SectionHeader(title = "Artists", showChevron = true)
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 28.dp),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        items(artists, key = { "artist_${it.artist}" }) { item ->
                            ArtistCircleCard(
                                item = item,
                                onClick = { onOpenArtist(item.artist) },
                            )
                        }
                    }
                }
            }
        }

        // Compact borderless Audio Lab quick-access card
        item(key = "audio_lab_tile") {
            AudioLabQuickCard(
                onClick = onOpenAudioLab,
                modifier = Modifier.padding(horizontal = 28.dp),
            )
        }
    }
}

@Composable
private fun FeaturedHeroBanner(
    heroTrack: Track?,
    selectedMood: String,
    onPlayHero: () -> Unit,
    onViewArtist: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val primaryArtist = remember(heroTrack?.artist) {
        heroTrack?.artist?.let { primaryArtistName(it) } ?: "Softify"
    }
    val heroCoverUrl = heroTrack?.coverUrl?.takeIf { it.isNotBlank() }
    val eyebrow = if (selectedMood != "All") {
        "MOOD · ${selectedMood.uppercase()}"
    } else {
        "PICKED FOR YOU"
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(196.dp)
            .clip(RoundedCornerShape(22.dp))
            .clipToBounds()
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF18181F), Color(0xFF111116)),
                ),
            )
            .clickable(onClick = onPlayHero),
    ) {
        // Deeply blurred full-bleed cover artwork tinting the entire banner harmoniously
        if (heroCoverUrl != null) {
            AsyncImage(
                model = heroCoverUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.35f
                        scaleY = 1.35f
                    }
                    .blur(64.dp)
                    .alpha(0.58f),
            )
        }

        // Soft horizontal obsidian gradient veil for crisp legibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0xD9111116),
                            0.55f to Color(0x94111116),
                            1.0f to Color(0x40111116),
                        ),
                    ),
                ),
        )

        // Cover art tightly grouped on the LEFT beside metadata & crisp action pills
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(140.dp)
                    .shadow(
                        elevation = 20.dp,
                        shape = RoundedCornerShape(16.dp),
                        ambientColor = Color(0x99000000),
                        spotColor = Color(0x99000000),
                    )
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF202028)),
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
                        tint = Color(0xAAFFFFFF),
                        modifier = Modifier.size(48.dp),
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = eyebrow,
                    color = Color(0xB8F5F5F7),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.2.sp,
                    maxLines = 1,
                )
                Text(
                    text = heroTrack?.title ?: "Start your next session",
                    color = StudioTextPrimary,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = 32.sp,
                    letterSpacing = (-0.6).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (heroTrack != null) {
                        listOfNotNull(
                            heroTrack.artist.takeIf { it.isNotBlank() },
                            heroTrack.album?.takeIf { it.isNotBlank() },
                        ).joinToString(" · ")
                    } else {
                        "Pick a mood above or play a track to personalize your feed"
                    },
                    color = Color(0xCCF5F5F7),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(Modifier.height(6.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(StudioTextPrimary)
                            .clickable(onClick = onPlayHero)
                            .padding(horizontal = 18.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = StudioCanvas,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = if (heroTrack != null) "Play" else "Explore",
                            color = StudioCanvas,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    if (heroTrack != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(StudioFrostedPill)
                                .clickable { onViewArtist(primaryArtist) }
                                .padding(horizontal = 18.dp, vertical = 9.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "View artist",
                                color = StudioTextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    showChevron: Boolean = false,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = title,
            color = StudioTextPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.4).sp,
        )
        if (showChevron) {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = StudioTextSecondary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun RecentlyPlayedCard(
    track: Track,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()

    Column(
        modifier = Modifier
            .width(156.dp)
            .clip(RoundedCornerShape(14.dp))
            .hoverable(interaction)
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(156.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (hovered) StudioElevated else StudioCard),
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
                    modifier = Modifier.size(38.dp),
                )
            }

            if (hovered) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x4009090B)),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(StudioTextPrimary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Play",
                        tint = StudioCanvas,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = track.title,
                color = StudioTextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = track.artist,
                color = StudioTextSecondary,
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RecommendedTrackTile(
    track: Track,
    onPlay: () -> Unit,
    onMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (hovered) StudioElevated else StudioCard)
            .hoverable(interaction)
            .clickable(onClick = onPlay)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF202028)),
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

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = track.title,
                color = StudioTextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = track.artist,
                color = StudioTextSecondary,
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (track.durationMs > 0L) {
            Text(
                text = formatTrackTime(track.durationMs),
                color = StudioTextMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
        }

        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(if (hovered) Color(0xFF272730) else StudioMenuBg)
                .clickable(onClick = onMenu),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.MoreHoriz,
                contentDescription = "Track options",
                tint = Color(0xFFD1D1D9),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun ArtistCircleCard(
    item: HomeArtistItem,
    onClick: () -> Unit,
) {
    val initial = item.artist.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()

    Column(
        modifier = Modifier
            .width(96.dp)
            .clip(RoundedCornerShape(14.dp))
            .hoverable(interaction)
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(if (hovered) StudioElevated else StudioCard),
            contentAlignment = Alignment.Center,
        ) {
            if (!item.coverUrl.isNullOrBlank()) {
                AsyncImage(
                    model = item.coverUrl,
                    contentDescription = item.artist,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(
                    text = initial,
                    color = StudioTextPrimary,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Text(
            text = item.artist,
            color = if (hovered) Color.White else StudioTextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun AudioLabQuickCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(74.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (hovered) StudioElevated else StudioCard)
            .hoverable(interaction)
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Audio Lab",
                color = StudioTextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.2).sp,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(StudioLiveGreen),
                )
                Text(
                    text = "LIVE · EQUALIZER, 8D, REVERB & FLAC",
                    color = StudioLiveGreen,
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
                modifier = Modifier.height(26.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val heights = listOf(0.42f, 0.84f, 0.56f, 1.0f, 0.68f, 0.46f)
                heights.forEachIndexed { idx, fraction ->
                    Box(
                        modifier = Modifier
                            .width(3.5.dp)
                            .fillMaxHeight(fraction)
                            .clip(RoundedCornerShape(50))
                            .background(if (idx == 3) StudioLiveGreen.copy(alpha = 0.9f) else Color(0xFF2E2E38)),
                    )
                }
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "Open Audio Lab",
                tint = StudioTextSecondary,
                modifier = Modifier.size(20.dp),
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

private fun formatTrackTime(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}

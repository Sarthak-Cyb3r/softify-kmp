package com.softify.feature.search

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MicExternalOn
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.Piano
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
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
import com.softify.core.model.Track

private data class CategoryTile(
    val label: String,
    val startColor: Color,
    val endColor: Color,
    val badgeBackColor: Color,
    val badgeFrontColor: Color,
    val icon: ImageVector,
    val backIcon: ImageVector,
)

private val MoodsAndMoments = listOf(
    CategoryTile("Chill", Color(0xFF17272A), Color(0xFF234147), Color(0xFF2C5B63), Color(0xFF3E7E89), Icons.Rounded.Spa, Icons.Rounded.Headphones),
    CategoryTile("Commute", Color(0xFF1B2430), Color(0xFF2B3B50), Color(0xFF3A5270), Color(0xFF4C6E96), Icons.Rounded.DirectionsCar, Icons.Rounded.Radio),
    CategoryTile("Energize", Color(0xFF2E2110), Color(0xFF4B3314), Color(0xFF6B471A), Color(0xFF936122), Icons.Rounded.Bolt, Icons.Rounded.Whatshot),
    CategoryTile("Feel good", Color(0xFF2C2612), Color(0xFF493E19), Color(0xFF6B5A20), Color(0xFF8E7728), Icons.Rounded.WbSunny, Icons.Rounded.Mood),
    CategoryTile("Focus", Color(0xFF1A2229), Color(0xFF283745), Color(0xFF354D63), Color(0xFF466985), Icons.Rounded.SelfImprovement, Icons.Rounded.Headphones),
    CategoryTile("Gaming", Color(0xFF201A33), Color(0xFF332657), Color(0xFF48367D), Color(0xFF624AA8), Icons.Rounded.SportsEsports, Icons.Rounded.Bolt),
    CategoryTile("Party", Color(0xFF331828), Color(0xFF542240), Color(0xFF752D58), Color(0xFF9B3A75), Icons.Rounded.Celebration, Icons.Rounded.GraphicEq),
    CategoryTile("Romance", Color(0xFF33171D), Color(0xFF56212C), Color(0xFF782B3B), Color(0xFF9F394F), Icons.Rounded.Favorite, Icons.Rounded.AutoAwesome),
    CategoryTile("Sad", Color(0xFF181D29), Color(0xFF263047), Color(0xFF354366), Color(0xFF455A88), Icons.Rounded.NightlightRound, Icons.Rounded.MusicNote),
    CategoryTile("Sleep", Color(0xFF151728), Color(0xFF232746), Color(0xFF313766), Color(0xFF414987), Icons.Rounded.Bedtime, Icons.Rounded.Spa),
    CategoryTile("Workout", Color(0xFF2F1A14), Color(0xFF52281C), Color(0xFF753826), Color(0xFF9C4B33), Icons.Rounded.FitnessCenter, Icons.Rounded.LocalFireDepartment),
)

private val Genres = listOf(
    CategoryTile("Hindi", Color(0xFF321E18), Color(0xFF543026), Color(0xFF754233), Color(0xFF9B5843), Icons.Rounded.MusicNote, Icons.Rounded.MicExternalOn),
    CategoryTile("Punjabi", Color(0xFF312214), Color(0xFF54371B), Color(0xFF754C24), Color(0xFF9E6630), Icons.Rounded.LocalFireDepartment, Icons.Rounded.GraphicEq),
    CategoryTile("Pop", Color(0xFF2E192A), Color(0xFF502648), Color(0xFF733566), Color(0xFF9A4689), Icons.Rounded.AutoAwesome, Icons.Rounded.Album),
    CategoryTile("Hip-hop", Color(0xFF2B1C14), Color(0xFF4A2E1E), Color(0xFF6B4229), Color(0xFF8E5736), Icons.Rounded.MicExternalOn, Icons.Rounded.Equalizer),
    CategoryTile("Desi hip-hop", Color(0xFF2C1E1B), Color(0xFF4C312B), Color(0xFF6E463C), Color(0xFF935E51), Icons.Rounded.Whatshot, Icons.Rounded.MicExternalOn),
    CategoryTile("Indian indie", Color(0xFF182924), Color(0xFF25453C), Color(0xFF346256), Color(0xFF468373), Icons.Rounded.Headphones, Icons.Rounded.Spa),
    CategoryTile("Indian pop", Color(0xFF321A24), Color(0xFF56273B), Color(0xFF783653), Color(0xFF9E486E), Icons.Rounded.MusicNote, Icons.Rounded.Favorite),
    CategoryTile("Ghazal/sufi", Color(0xFF261C2C), Color(0xFF412D4D), Color(0xFF5D406E), Color(0xFF7B5591), Icons.Rounded.NightlightRound, Icons.Rounded.Piano),
    CategoryTile("R&B & soul", Color(0xFF241B2E), Color(0xFF3E2A52), Color(0xFF5A3B78), Color(0xFF784EA0), Icons.Rounded.Favorite, Icons.Rounded.Headphones),
    CategoryTile("Rock", Color(0xFF2E1818), Color(0xFF4F2424), Color(0xFF713232), Color(0xFF964242), Icons.Rounded.Bolt, Icons.Rounded.GraphicEq),
    CategoryTile("Metal", Color(0xFF1E1E22), Color(0xFF32323A), Color(0xFF474754), Color(0xFF5E5E70), Icons.Rounded.Whatshot, Icons.Rounded.Equalizer),
    CategoryTile("Jazz", Color(0xFF1D2430), Color(0xFF2E3C52), Color(0xFF405675), Color(0xFF54729C), Icons.Rounded.Piano, Icons.Rounded.Album),
    CategoryTile("Classical", Color(0xFF28231A), Color(0xFF453B29), Color(0xFF635439), Color(0xFF836F4C), Icons.Rounded.Piano, Icons.Rounded.MusicNote),
    CategoryTile("Dance & electronic", Color(0xFF16252F), Color(0xFF213F52), Color(0xFF2E5975), Color(0xFF3D779C), Icons.Rounded.Equalizer, Icons.Rounded.Bolt),
    CategoryTile("Folk & acoustic", Color(0xFF24291A), Color(0xFF3C4628), Color(0xFF556438), Color(0xFF71854A), Icons.Rounded.Spa, Icons.Rounded.MusicNote),
    CategoryTile("Lo-fi", Color(0xFF1C202B), Color(0xFF2D364A), Color(0xFF404E6B), Color(0xFF54688F), Icons.Rounded.Headphones, Icons.Rounded.Bedtime),
    CategoryTile("K-Pop", Color(0xFF2F1B2B), Color(0xFF522A4A), Color(0xFF763A6A), Color(0xFF9D4D8D), Icons.Rounded.AutoAwesome, Icons.Rounded.Celebration),
    CategoryTile("J-Pop", Color(0xFF2A1D2E), Color(0xFF472F50), Color(0xFF674375), Color(0xFF895A9B), Icons.Rounded.MusicNote, Icons.Rounded.AutoAwesome),
    CategoryTile("Latin", Color(0xFF322016), Color(0xFF573420), Color(0xFF7B482C), Color(0xFFA3603B), Icons.Rounded.Celebration, Icons.Rounded.LocalFireDepartment),
    CategoryTile("Arabic", Color(0xFF2B2318), Color(0xFF4A3A24), Color(0xFF6B5432), Color(0xFF8F7042), Icons.Rounded.Public, Icons.Rounded.MusicNote),
    CategoryTile("Carnatic", Color(0xFF2D211A), Color(0xFF4D3528), Color(0xFF6E4B38), Color(0xFF92644A), Icons.Rounded.SelfImprovement, Icons.Rounded.Piano),
    CategoryTile("Hindustani", Color(0xFF291D23), Color(0xFF472E3B), Color(0xFF664255), Color(0xFF885871), Icons.Rounded.SelfImprovement, Icons.Rounded.MusicNote),
    CategoryTile("Devotional", Color(0xFF2C2516), Color(0xFF4D3F22), Color(0xFF6F5B30), Color(0xFF947A3F), Icons.Rounded.WbSunny, Icons.Rounded.Spa),
    CategoryTile("Decades", Color(0xFF22222B), Color(0xFF373748), Color(0xFF4E4E68), Color(0xFF67678A), Icons.Rounded.Album, Icons.Rounded.Radio),
    CategoryTile("Bengali", Color(0xFF1A2829), Color(0xFF294446), Color(0xFF3A6266), Color(0xFF4E8287), Icons.Rounded.MusicNote, Icons.Rounded.Spa),
    CategoryTile("Tamil", Color(0xFF2E1E1D), Color(0xFF50312F), Color(0xFF724542), Color(0xFF985C58), Icons.Rounded.GraphicEq, Icons.Rounded.MicExternalOn),
    CategoryTile("Telugu", Color(0xFF232530), Color(0xFF383C52), Color(0xFF4F5675), Color(0xFF69729C), Icons.Rounded.Album, Icons.Rounded.LocalFireDepartment),
    CategoryTile("Malayalam", Color(0xFF1A2922), Color(0xFF2A4638), Color(0xFF3B6350), Color(0xFF4E846B), Icons.Rounded.Spa, Icons.Rounded.MusicNote),
    CategoryTile("Marathi", Color(0xFF2E2219), Color(0xFF503827), Color(0xFF725036), Color(0xFF986B48), Icons.Rounded.Radio, Icons.Rounded.MusicNote),
    CategoryTile("Country & Americana", Color(0xFF2A2118), Color(0xFF473625), Color(0xFF664E34), Color(0xFF886845), Icons.Rounded.DirectionsCar, Icons.Rounded.Radio),
    CategoryTile("Indie & alternative", Color(0xFF1E2624), Color(0xFF31403C), Color(0xFF455C56), Color(0xFF5C7A72), Icons.Rounded.Headphones, Icons.Rounded.Album),
    CategoryTile("Reggae & caribbean", Color(0xFF1C291C), Color(0xFF2D462E), Color(0xFF406441), Color(0xFF558557), Icons.Rounded.WbSunny, Icons.Rounded.GraphicEq),
)

@Composable
fun SearchScreen(
    results: List<Track>,
    isSearching: Boolean,
    onSearch: (String) -> Unit,
    onPlayTrack: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onAddToPlaylist: ((Track) -> Unit)? = null,
    onTrackMenu: (Track) -> Unit = {},
) {
    val tokens = SoftifyTokens.current
    val canvasColor = if (tokens.isGlass) tokens.background else Color(0xFF0A0A0A)
    val surfaceColor = if (tokens.isGlass) tokens.card else Color(0xFF161616)
    val searchBarColor = if (tokens.isGlass) tokens.surfaceElevated else Color(0xFF1C1C1C)
    val wellColor = if (tokens.isGlass) tokens.surfaceElevated else Color(0xFF242424)
    val borderColor = if (tokens.isGlass) tokens.glassBorder else Color(0xFF262626)
    val hairlineBorder = if (tokens.isGlass) tokens.glassBorder else Color(0x1FFFFFFF)

    var query by remember { mutableStateOf("") }
    var searchFocused by remember { mutableStateOf(false) }
    var hasSearched by remember { mutableStateOf(false) }
    var clearedLocally by remember { mutableStateOf(false) }

    fun submitSearch(raw: String) {
        val trimmed = raw.trim()
        if (trimmed.isNotEmpty()) {
            hasSearched = true
            clearedLocally = false
            onSearch(trimmed)
        }
    }

    val showingResults = results.isNotEmpty() && !(clearedLocally && query.isEmpty())

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(canvasColor)
            .padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Search",
            color = Color.White,
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.5).sp,
        )

        // Mochy rounded #1C1C1C search bar with white submit pill
        val activeBorder = if (searchFocused) Color(0x55FFFFFF) else borderColor
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(50))
                .background(searchBarColor)
                .border(1.dp, activeBorder, RoundedCornerShape(50))
                .padding(start = 16.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = if (searchFocused) Color.White else Color(0xFF8E8E93),
                modifier = Modifier.size(20.dp),
            )
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = "Search for tracks, albums, lyrics...",
                        color = Color(0xFF8E8E93),
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = {
                        query = it
                        if (it.isNotEmpty()) clearedLocally = false
                    },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    cursorBrush = SolidColor(Color.White),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { submitSearch(query) }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { searchFocused = it.isFocused },
                )
            }
            if (query.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF2A2A2A))
                        .clickable {
                            query = ""
                            hasSearched = false
                            clearedLocally = true
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        tint = Color(0xFFE5E5E5),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            val canSubmit = query.isNotBlank() && !isSearching
            Box(
                modifier = Modifier
                    .height(40.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (query.isNotBlank()) Color.White else Color(0xFF2A2A2A))
                    .clickable(enabled = canSubmit) { submitSearch(query) }
                    .padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (isSearching) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = if (query.isNotBlank()) Color(0xFF0A0A0A) else Color.White,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Text(
                        text = "Search",
                        color = if (query.isNotBlank()) Color(0xFF0A0A0A) else Color(0xFF9E9E9E),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        when {
            isSearching && !showingResults -> {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = surfaceColor,
                    border = BorderStroke(1.dp, hairlineBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color.White,
                            strokeWidth = 2.dp,
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Searching catalog...",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Looking up \"$query\"",
                                color = Color(0xFF8E8E93),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            showingResults -> {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${results.size} ${if (results.size == 1) "result" else "results"}",
                        color = Color(0xFF8E8E93),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (isSearching) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(12.dp),
                                color = Color.White,
                                strokeWidth = 1.5.dp,
                            )
                            Text("Updating...", color = Color(0xFF8E8E93), fontSize = 11.sp)
                        }
                    }
                }
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    itemsIndexed(results, key = { idx, t -> "${idx}_${t.id}" }) { _, track ->
                        SearchTrackRow(
                            track = track,
                            cardColor = surfaceColor,
                            borderColor = hairlineBorder,
                            wellColor = wellColor,
                            onPlay = { onPlayTrack(track) },
                            onAddToQueue = { onAddToQueue(track) },
                            onAddToPlaylist = onAddToPlaylist?.let { cb -> { cb(track) } },
                            onTrackMenu = { onTrackMenu(track) },
                        )
                    }
                }
            }

            else -> {
                val moodRows = remember { MoodsAndMoments.chunked(2) }
                val genreRows = remember { Genres.chunked(2) }

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    if (hasSearched && !isSearching) {
                        item(key = "no_results_hint") {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = surfaceColor,
                                border = BorderStroke(1.dp, hairlineBorder),
                                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = null,
                                        tint = Color(0xFF8E8E93),
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "No tracks found for \"$query\". Explore a mood or genre below.",
                                        color = Color(0xFF9E9E9E),
                                        fontSize = 13.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    item(key = "header_moods") {
                        Text(
                            text = "Moods & moments",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
                        )
                    }

                    items(moodRows, key = { row -> "mood_${row.first().label}" }) { row ->
                        CategoryGridRow(
                            pair = row,
                            onSelect = { label ->
                                val q = "$label music"
                                query = q
                                submitSearch(q)
                            },
                        )
                    }

                    item(key = "header_genres") {
                        Text(
                            text = "Genres",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 14.dp, bottom = 2.dp),
                        )
                    }

                    items(genreRows, key = { row -> "genre_${row.first().label}" }) { row ->
                        CategoryGridRow(
                            pair = row,
                            onSelect = { label ->
                                val q = "$label music"
                                query = q
                                submitSearch(q)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryGridRow(
    pair: List<CategoryTile>,
    onSelect: (String) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        pair.forEach { tile ->
            MoodGenreTile(
                tile = tile,
                modifier = Modifier.weight(1f),
                onClick = { onSelect(tile.label) },
            )
        }
        if (pair.size == 1) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun MoodGenreTile(
    tile: CategoryTile,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .height(72.dp)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(tile.startColor, tile.endColor),
                ),
            )
            .border(1.dp, Color(0x1CFFFFFF), shape)
            .clickable(onClick = onClick),
    ) {
        // Two tilted overlapping mini square accent/icon cards pinned to the right edge
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .offset(x = (-22).dp, y = (-2).dp)
                .size(38.dp)
                .graphicsLayer { rotationZ = -14f }
                .clip(RoundedCornerShape(8.dp))
                .background(tile.badgeBackColor)
                .border(1.dp, Color(0x2EFFFFFF), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = tile.backIcon,
                contentDescription = null,
                tint = Color(0xCCE5E5E5),
                modifier = Modifier.size(16.dp),
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .offset(x = 6.dp, y = 10.dp)
                .size(44.dp)
                .graphicsLayer { rotationZ = 11f }
                .clip(RoundedCornerShape(9.dp))
                .background(tile.badgeFrontColor)
                .border(1.dp, Color(0x42FFFFFF), RoundedCornerShape(9.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = tile.icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(20.dp),
            )
        }

        Text(
            text = tile.label,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 17.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 14.dp, end = 66.dp),
        )
    }
}

@Composable
private fun SearchTrackRow(
    track: Track,
    cardColor: Color,
    borderColor: Color,
    wellColor: Color,
    onPlay: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: (() -> Unit)?,
    onTrackMenu: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(cardColor)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable(onClick = onPlay)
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
                text = listOfNotNull(track.artist, track.album?.takeIf { it.isNotBlank() }).joinToString(" · "),
                color = Color(0xFF8E8E93),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (track.durationMs > 0L) {
            Text(
                text = formatTrackDuration(track.durationMs),
                color = Color(0xFF8E8E93),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 10.dp),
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
                    .background(Color.White)
                    .clickable(onClick = onPlay),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Play track",
                    tint = Color(0xFF0A0A0A),
                    modifier = Modifier.size(18.dp),
                )
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(wellColor)
                    .border(1.dp, borderColor, CircleShape)
                    .clickable(onClick = onAddToQueue),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Add to queue",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }
            if (onAddToPlaylist != null) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(wellColor)
                        .border(1.dp, borderColor, CircleShape)
                        .clickable(onClick = onAddToPlaylist),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlaylistAdd,
                        contentDescription = "Add to playlist",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(wellColor)
                    .border(1.dp, borderColor, CircleShape)
                    .clickable(onClick = onTrackMenu),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreHoriz,
                    contentDescription = "Track options",
                    tint = Color(0xFFE5E5E5),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

private fun formatTrackDuration(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}

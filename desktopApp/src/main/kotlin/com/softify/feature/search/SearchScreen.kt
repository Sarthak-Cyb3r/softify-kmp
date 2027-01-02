package com.softify.feature.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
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
import com.softify.data.search.CompositeSearchEngine
import com.softify.data.search.SearchSourceFilter
import kotlinx.coroutines.delay

private val StudioCanvas = Color(0xFF000000)
private val StudioCard = Color(0xFF111114)
private val StudioElevated = Color(0xFF1A1A1F)
private val StudioPill = Color(0xFF1B1B20)
private val StudioTextPrimary = Color(0xFFF7F7FA)
private val StudioTextSecondary = Color(0xFF9A9AA3)
private val StudioTextMuted = Color(0xFF63636D)
private val StudioLiveGreen = Color(0xFF4ADE80)

private data class CategoryTile(
    val label: String,
    val startColor: Color,
    val endColor: Color,
    val backCardTop: Color,
    val backCardBottom: Color,
    val frontCardTop: Color,
    val frontCardBottom: Color,
    val icon: ImageVector,
    val backIcon: ImageVector,
)

// Curated muted editorial pastel palette
private val Olive = Color(0xFF5C4E38)
private val Sage = Color(0xFF5A7658)
private val Slate = Color(0xFF4D4F54)
private val Purple = Color(0xFF5E467F)
private val Crimson = Color(0xFF723232)
private val Forest = Color(0xFF2E5F34)
private val Bronze = Color(0xFF785233)
private val Denim = Color(0xFF4F5A72)
private val Ochre = Color(0xFF6E6234)

private val MoodsAndMoments = listOf(
    CategoryTile("Chill", Denim, Color(0xFF292E3A), Color(0xFF404856), Color(0xFF252A34), Color(0xFF7893A8), Color(0xFF3E4C5E), Icons.Rounded.Spa, Icons.Rounded.Headphones),
    CategoryTile("Commute", Ochre, Color(0xFF322C18), Color(0xFF524729), Color(0xFF2A2414), Color(0xFFA08D50), Color(0xFF544928), Icons.Rounded.DirectionsCar, Icons.Rounded.Radio),
    CategoryTile("Energize", Olive, Color(0xFF2C261B), Color(0xFF4D412E), Color(0xFF252017), Color(0xFFC29057), Color(0xFF674775), Icons.Rounded.Bolt, Icons.Rounded.Whatshot),
    CategoryTile("Feel good", Sage, Color(0xFF263327), Color(0xFF4B5F4A), Color(0xFF253226), Color(0xFF8AA882), Color(0xFF445940), Icons.Rounded.WbSunny, Icons.Rounded.Mood),
    CategoryTile("Focus", Slate, Color(0xFF26272B), Color(0xFF3E4852), Color(0xFF20252A), Color(0xFF6F7E89), Color(0xFF394148), Icons.Rounded.SelfImprovement, Icons.Rounded.Headphones),
    CategoryTile("Gaming", Slate, Color(0xFF222327), Color(0xFF4A3E52), Color(0xFF25202B), Color(0xFF805D9B), Color(0xFF3E5278), Icons.Rounded.SportsEsports, Icons.Rounded.Bolt),
    CategoryTile("Party", Purple, Color(0xFF282036), Color(0xFF704260), Color(0xFF322036), Color(0xFFA84D79), Color(0xFF4A356E), Icons.Rounded.Celebration, Icons.Rounded.GraphicEq),
    CategoryTile("Romance", Crimson, Color(0xFF321818), Color(0xFF5C302D), Color(0xFF2B1717), Color(0xFF9F5157), Color(0xFF4F2429), Icons.Rounded.Favorite, Icons.Rounded.AutoAwesome),
    CategoryTile("Sad", Slate, Color(0xFF232428), Color(0xFF4B3D39), Color(0xFF241E1C), Color(0xFF7F3434), Color(0xFF321D1D), Icons.Rounded.NightlightRound, Icons.Rounded.MusicNote),
    CategoryTile("Sleep", Purple, Color(0xFF271F36), Color(0xFF3D344E), Color(0xFF211C2B), Color(0xFF5E5673), Color(0xFF2E2A3A), Icons.Rounded.Bedtime, Icons.Rounded.Spa),
    CategoryTile("Workout", Bronze, Color(0xFF342318), Color(0xFF593D28), Color(0xFF2A1D14), Color(0xFF9B6842), Color(0xFF4D3220), Icons.Rounded.FitnessCenter, Icons.Rounded.LocalFireDepartment),
    CategoryTile("Late night", Denim, Color(0xFF1F2334), Color(0xFF394263), Color(0xFF1A1E2E), Color(0xFF7286BD), Color(0xFF323C59), Icons.Rounded.NightlightRound, Icons.Rounded.Headphones),
)

private val Genres = listOf(
    CategoryTile("African", Forest, Color(0xFF152B19), Color(0xFF2B5231), Color(0xFF16291A), Color(0xFF49824E), Color(0xFF234227), Icons.Rounded.Public, Icons.Rounded.GraphicEq),
    CategoryTile("Arabic", Bronze, Color(0xFF332215), Color(0xFF5C3E26), Color(0xFF2B1D12), Color(0xFF9E6B42), Color(0xFF4F341F), Icons.Rounded.Public, Icons.Rounded.MusicNote),
    CategoryTile("Hindi", Crimson, Color(0xFF331818), Color(0xFF5A2A2A), Color(0xFF291414), Color(0xFF994A4A), Color(0xFF4C2323), Icons.Rounded.MusicNote, Icons.Rounded.MicExternalOn),
    CategoryTile("Punjabi", Ochre, Color(0xFF302B17), Color(0xFF564B28), Color(0xFF2A2413), Color(0xFF9B884C), Color(0xFF4C4224), Icons.Rounded.LocalFireDepartment, Icons.Rounded.GraphicEq),
    CategoryTile("Pop", Purple, Color(0xFF281E37), Color(0xFF4D3B68), Color(0xFF241B32), Color(0xFF8A6EB3), Color(0xFF44355B), Icons.Rounded.AutoAwesome, Icons.Rounded.Album),
    CategoryTile("Hip-hop", Olive, Color(0xFF292319), Color(0xFF4C402D), Color(0xFF231E15), Color(0xFF897452), Color(0xFF433827), Icons.Rounded.MicExternalOn, Icons.Rounded.Equalizer),
    CategoryTile("Desi hip-hop", Bronze, Color(0xFF312117), Color(0xFF583B29), Color(0xFF291C13), Color(0xFF956445), Color(0xFF4A3122), Icons.Rounded.Whatshot, Icons.Rounded.MicExternalOn),
    CategoryTile("Indian indie", Sage, Color(0xFF253226), Color(0xFF455D45), Color(0xFF212D21), Color(0xFF7FA37D), Color(0xFF3E523D), Icons.Rounded.Headphones, Icons.Rounded.Spa),
    CategoryTile("Indian pop", Crimson, Color(0xFF31181B), Color(0xFF5A2D33), Color(0xFF2B1619), Color(0xFF9A5059), Color(0xFF4D262B), Icons.Rounded.MusicNote, Icons.Rounded.Favorite),
    CategoryTile("Ghazal/sufi", Purple, Color(0xFF261D35), Color(0xFF483764), Color(0xFF221A30), Color(0xFF7E64AA), Color(0xFF3F3156), Icons.Rounded.NightlightRound, Icons.Rounded.Piano),
    CategoryTile("R&B & soul", Denim, Color(0xFF242A37), Color(0xFF424C64), Color(0xFF202531), Color(0xFF7484A6), Color(0xFF3A4356), Icons.Rounded.Favorite, Icons.Rounded.Headphones),
    CategoryTile("Rock", Crimson, Color(0xFF2F1717), Color(0xFF542828), Color(0xFF291414), Color(0xFF8E4545), Color(0xFF462222), Icons.Rounded.Bolt, Icons.Rounded.GraphicEq),
    CategoryTile("Metal", Slate, Color(0xFF212226), Color(0xFF3E4048), Color(0xFF1E1F23), Color(0xFF6B6F7A), Color(0xFF35383E), Icons.Rounded.Whatshot, Icons.Rounded.Equalizer),
    CategoryTile("Jazz", Denim, Color(0xFF242936), Color(0xFF414C62), Color(0xFF1F242E), Color(0xFF7283A3), Color(0xFF384152), Icons.Rounded.Piano, Icons.Rounded.Album),
    CategoryTile("Classical", Olive, Color(0xFF2A241A), Color(0xFF4D4230), Color(0xFF241F16), Color(0xFF8A7757), Color(0xFF443A2A), Icons.Rounded.Piano, Icons.Rounded.MusicNote),
    CategoryTile("Dance & electronic", Denim, Color(0xFF212735), Color(0xFF3C4762), Color(0xFF1E2432), Color(0xFF6D81AA), Color(0xFF354056), Icons.Rounded.Equalizer, Icons.Rounded.Bolt),
    CategoryTile("Folk & acoustic", Sage, Color(0xFF243125), Color(0xFF435B44), Color(0xFF202B20), Color(0xFF7B9D7A), Color(0xFF3C4F3C), Icons.Rounded.Spa, Icons.Rounded.MusicNote),
    CategoryTile("Lo-fi", Slate, Color(0xFF222429), Color(0xFF3F434C), Color(0xFF1E2025), Color(0xFF6E7584), Color(0xFF373B43), Icons.Rounded.Headphones, Icons.Rounded.Bedtime),
    CategoryTile("K-Pop", Purple, Color(0xFF291F38), Color(0xFF4E3B6B), Color(0xFF251C33), Color(0xFF8D70B8), Color(0xFF45365D), Icons.Rounded.AutoAwesome, Icons.Rounded.Celebration),
    CategoryTile("J-Pop", Denim, Color(0xFF232836), Color(0xFF414B65), Color(0xFF1E2330), Color(0xFF7183AA), Color(0xFF384156), Icons.Rounded.MusicNote, Icons.Rounded.AutoAwesome),
    CategoryTile("Latin", Bronze, Color(0xFF322217), Color(0xFF5C3E2A), Color(0xFF2B1D14), Color(0xFF9E6B47), Color(0xFF4F3523), Icons.Rounded.Celebration, Icons.Rounded.LocalFireDepartment),
    CategoryTile("Carnatic", Ochre, Color(0xFF2D2816), Color(0xFF524827), Color(0xFF262213), Color(0xFF938148), Color(0xFF493F23), Icons.Rounded.SelfImprovement, Icons.Rounded.Piano),
    CategoryTile("Hindustani", Crimson, Color(0xFF301819), Color(0xFF582C2E), Color(0xFF291516), Color(0xFF944C50), Color(0xFF492527), Icons.Rounded.SelfImprovement, Icons.Rounded.MusicNote),
    CategoryTile("Devotional", Ochre, Color(0xFF2F2917), Color(0xFF554A28), Color(0xFF282314), Color(0xFF97844C), Color(0xFF4B4125), Icons.Rounded.WbSunny, Icons.Rounded.Spa),
    CategoryTile("Decades", Olive, Color(0xFF292319), Color(0xFF4B402E), Color(0xFF231E15), Color(0xFF867252), Color(0xFF423828), Icons.Rounded.Album, Icons.Rounded.Radio),
    CategoryTile("Bengali", Sage, Color(0xFF233025), Color(0xFF405843), Color(0xFF1E2A20), Color(0xFF769978), Color(0xFF3A4D3B), Icons.Rounded.MusicNote, Icons.Rounded.Spa),
    CategoryTile("Tamil", Bronze, Color(0xFF322117), Color(0xFF5A3B29), Color(0xFF291B13), Color(0xFF996646), Color(0xFF4C3323), Icons.Rounded.GraphicEq, Icons.Rounded.MicExternalOn),
    CategoryTile("Telugu", Denim, Color(0xFF222735), Color(0xFF3F4963), Color(0xFF1D222F), Color(0xFF6F81A9), Color(0xFF364056), Icons.Rounded.Album, Icons.Rounded.LocalFireDepartment),
    CategoryTile("Malayalam", Forest, Color(0xFF162C1A), Color(0xFF295130), Color(0xFF152919), Color(0xFF4A834F), Color(0xFF244327), Icons.Rounded.Spa, Icons.Rounded.MusicNote),
    CategoryTile("Marathi", Olive, Color(0xFF2B2419), Color(0xFF4E412E), Color(0xFF241E15), Color(0xFF8B7553), Color(0xFF453A29), Icons.Rounded.Radio, Icons.Rounded.MusicNote),
    CategoryTile("Country & Americana", Bronze, Color(0xFF312116), Color(0xFF593C27), Color(0xFF291C12), Color(0xFF976743), Color(0xFF4B3321), Icons.Rounded.DirectionsCar, Icons.Rounded.Radio),
    CategoryTile("Indie & alternative", Slate, Color(0xFF222327), Color(0xFF3F4149), Color(0xFF1E1F23), Color(0xFF6E717E), Color(0xFF37393F), Icons.Rounded.Headphones, Icons.Rounded.Album),
    CategoryTile("Reggae & caribbean", Forest, Color(0xFF162C1A), Color(0xFF2A5231), Color(0xFF152919), Color(0xFF4B8550), Color(0xFF254428), Icons.Rounded.WbSunny, Icons.Rounded.GraphicEq),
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
    suggestions: List<String> = emptyList(),
    recentQueries: List<String> = emptyList(),
    onQueryChange: (String) -> Unit = {},
    onClearHistory: () -> Unit = {},
    artworkUrls: List<String> = emptyList(),
    ytmMoodSections: List<com.softify.data.search.YtmMoodSection> = emptyList(),
    onFetchMoodShelves: (suspend (com.softify.data.search.YtmMoodCategory) -> List<com.softify.data.search.YtmCategoryShelf>)? = null,
    onFetchMoodPlaylistTracks: (suspend (String) -> List<Track>)? = null,
    onPlayAllTracks: (List<Track>, Int) -> Unit = { list, idx -> list.getOrNull(idx)?.let(onPlayTrack) },
) {
    val tokens = SoftifyTokens.current
    val canvasColor = if (tokens.isGlass) tokens.background else StudioCanvas
    val cardColor = if (tokens.isGlass) tokens.card else StudioCard
    val hoverColor = if (tokens.isGlass) tokens.cardHover else StudioElevated
    val pillColor = if (tokens.isGlass) tokens.surfaceElevated else StudioPill

    var query by remember { mutableStateOf("") }
    var hasSearched by remember { mutableStateOf(false) }
    var clearedLocally by remember { mutableStateOf(false) }
    var sourceFilter by remember { mutableStateOf(SearchSourceFilter.ALL) }
    var showSuggestions by remember { mutableStateOf(false) }

    LaunchedEffect(query) {
        val trimmed = query.trim()
        if (trimmed.length >= 2) {
            delay(250L)
            onQueryChange(trimmed)
        } else {
            onQueryChange("")
        }
    }

    fun submitSearch(raw: String) {
        val trimmed = raw.trim()
        if (trimmed.isNotEmpty()) {
            hasSearched = true
            clearedLocally = false
            showSuggestions = false
            sourceFilter = SearchSourceFilter.ALL
            onSearch(trimmed)
        }
    }

    val filteredResults = remember(results, sourceFilter) {
        CompositeSearchEngine.filterBySource(results, sourceFilter)
    }
    val showingResults = results.isNotEmpty() && !(clearedLocally && query.isEmpty()) && !showSuggestions

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(canvasColor)
            .padding(start = 28.dp, end = 28.dp, top = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text(
            text = "Search",
            color = StudioTextPrimary,
            fontSize = 30.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.6).sp,
        )

        // Sleek borderless #141418 pill search bar (48.dp tall)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(50))
                .background(cardColor)
                .padding(start = 18.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = StudioTextSecondary,
                modifier = Modifier.size(19.dp),
            )
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = "Search tracks, artists, albums, or lyrics",
                        color = StudioTextMuted,
                        fontSize = 14.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = {
                        query = it
                        if (it.isNotEmpty()) {
                            clearedLocally = false
                            showSuggestions = true
                        } else {
                            showSuggestions = false
                        }
                    },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = StudioTextPrimary,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    cursorBrush = SolidColor(StudioTextPrimary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { submitSearch(query) }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(pillColor)
                        .clickable {
                            query = ""
                            hasSearched = false
                            clearedLocally = true
                            showSuggestions = false
                            sourceFilter = SearchSourceFilter.ALL
                            onQueryChange("")
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        tint = Color(0xFFDADAE0),
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
            val canSubmit = query.isNotBlank() && !isSearching
            if (query.isNotBlank() || isSearching) {
                Box(
                    modifier = Modifier
                        .height(36.dp)
                        .clip(RoundedCornerShape(50))
                        .background(StudioTextPrimary)
                        .clickable(enabled = canSubmit) { submitSearch(query) }
                        .padding(horizontal = 18.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSearching) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            color = StudioCanvas,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Text(
                            text = "Search",
                            color = StudioCanvas,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        // Smooth borderless live autocomplete suggestions
        if (showSuggestions && suggestions.isNotEmpty() && query.trim().length >= 2) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(cardColor)
                    .padding(vertical = 6.dp),
            ) {
                suggestions.take(6).forEach { suggestion ->
                    val interaction = remember { MutableInteractionSource() }
                    val hovered by interaction.collectIsHoveredAsState()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (hovered) hoverColor else Color.Transparent)
                            .hoverable(interaction)
                            .clickable {
                                query = suggestion
                                submitSearch(suggestion)
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = StudioTextMuted,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = suggestion,
                            color = StudioTextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        when {
            isSearching && !showingResults -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(cardColor)
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = StudioTextPrimary,
                        strokeWidth = 2.dp,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Searching catalog...",
                            color = StudioTextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Looking up \"$query\"",
                            color = StudioTextSecondary,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            showingResults -> {
                val availableFilters = remember(results) {
                    SearchSourceFilter.entries.filter { filter ->
                        filter == SearchSourceFilter.ALL || CompositeSearchEngine.filterBySource(results, filter).isNotEmpty()
                    }
                }
                if (availableFilters.size > 2) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        items(availableFilters, key = { it.name }) { filter ->
                            val selected = filter == sourceFilter
                            Box(
                                modifier = Modifier
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(if (selected) StudioTextPrimary else pillColor)
                                    .clickable { sourceFilter = filter }
                                    .padding(horizontal = 16.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = filter.label,
                                    color = if (selected) StudioCanvas else Color(0xFFDADAE0),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${filteredResults.size} ${if (filteredResults.size == 1) "result" else "results"}",
                        color = StudioTextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                    )
                    if (isSearching) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(12.dp),
                                color = StudioTextPrimary,
                                strokeWidth = 1.5.dp,
                            )
                            Text("Updating...", color = StudioTextSecondary, fontSize = 12.sp)
                        }
                    }
                }

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    contentPadding = PaddingValues(bottom = 32.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    itemsIndexed(filteredResults, key = { idx, t -> "${idx}_${t.id}" }) { _, track ->
                        SearchTrackRow(
                            track = track,
                            wellColor = cardColor,
                            hoverColor = hoverColor,
                            pillColor = pillColor,
                            onPlay = { onPlayTrack(track) },
                            onAddToQueue = { onAddToQueue(track) },
                            onAddToPlaylist = onAddToPlaylist?.let { cb -> { cb(track) } },
                            onTrackMenu = { onTrackMenu(track) },
                        )
                    }
                }
            }

            else -> {
                val cleanArtworkUrls = remember(artworkUrls) {
                    artworkUrls.filter { it.isNotBlank() }.distinct()
                }
                BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    val columns = when {
                        maxWidth >= 620.dp -> 3
                        else -> 2
                    }
                    val moodRows = remember(columns) { MoodsAndMoments.chunked(columns) }
                    val genreRows = remember(columns) { Genres.chunked(columns) }

                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 32.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        if (hasSearched && !isSearching) {
                            item(key = "no_results_hint") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 4.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(cardColor)
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = null,
                                        tint = StudioTextSecondary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "No tracks found for \"$query\". Explore a mood or genre below.",
                                        color = StudioTextSecondary,
                                        fontSize = 13.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        if (recentQueries.isNotEmpty()) {
                            item(key = "recent_queries") {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "Recent searches",
                                            color = StudioTextPrimary,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = "Clear",
                                            color = StudioTextSecondary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable(onClick = onClearHistory)
                                                .padding(horizontal = 8.dp, vertical = 3.dp),
                                        )
                                    }
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(recentQueries.take(12), key = { "hist_$it" }) { past ->
                                            Box(
                                                modifier = Modifier
                                                    .height(34.dp)
                                                    .clip(RoundedCornerShape(50))
                                                    .background(pillColor)
                                                    .clickable {
                                                        query = past
                                                        submitSearch(past)
                                                    }
                                                    .padding(horizontal = 14.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = past,
                                                    color = Color(0xFFDADAE0),
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (ytmMoodSections.isNotEmpty() && onFetchMoodShelves != null && onFetchMoodPlaylistTracks != null) {
                            item(key = "ytm_moods_and_genres_live") {
                                MoodsAndGenresBrowser(
                                    sections = ytmMoodSections,
                                    onFetchShelves = onFetchMoodShelves,
                                    onFetchPlaylistTracks = onFetchMoodPlaylistTracks,
                                    onPlayTracks = onPlayAllTracks,
                                )
                            }
                        } else {
                            item(key = "header_moods") {
                                Text(
                                    text = "Moods & moments",
                                    color = StudioTextPrimary,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.4).sp,
                                    modifier = Modifier.padding(top = 2.dp, bottom = 2.dp),
                                )
                            }

                            items(moodRows, key = { row -> "mood_${columns}_${row.first().label}" }) { row ->
                                val rowStartIndex = remember(row) {
                                    MoodsAndMoments.indexOfFirst { it.label == row.first().label }.coerceAtLeast(0)
                                }
                                CategoryGridRow(
                                    tiles = row,
                                    columns = columns,
                                    baseIndex = rowStartIndex,
                                    artworkUrls = cleanArtworkUrls,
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
                                    color = StudioTextPrimary,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.4).sp,
                                    modifier = Modifier.padding(top = 14.dp, bottom = 2.dp),
                                )
                            }

                            items(genreRows, key = { row -> "genre_${columns}_${row.first().label}" }) { row ->
                                val rowStartIndex = remember(row) {
                                    MoodsAndMoments.size + Genres.indexOfFirst { it.label == row.first().label }.coerceAtLeast(0)
                                }
                                CategoryGridRow(
                                    tiles = row,
                                    columns = columns,
                                    baseIndex = rowStartIndex,
                                    artworkUrls = cleanArtworkUrls,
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
    }
}

@Composable
private fun CategoryGridRow(
    tiles: List<CategoryTile>,
    columns: Int,
    baseIndex: Int,
    artworkUrls: List<String>,
    onSelect: (String) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        tiles.forEachIndexed { idx, tile ->
            val globalIdx = baseIndex + idx
            val backUrl = if (artworkUrls.isNotEmpty()) {
                artworkUrls[(globalIdx * 2) % artworkUrls.size]
            } else null
            val frontUrl = if (artworkUrls.isNotEmpty()) {
                val baseIdx = (globalIdx * 2) % artworkUrls.size
                val rawIdx = (globalIdx * 2 + 3) % artworkUrls.size
                val safeIdx = if (artworkUrls.size > 1 && rawIdx == baseIdx) {
                    (rawIdx + 1) % artworkUrls.size
                } else rawIdx
                artworkUrls[safeIdx]
            } else null

            MoodGenreTile(
                tile = tile,
                backCoverUrl = backUrl,
                frontCoverUrl = frontUrl,
                modifier = Modifier.weight(1f),
                onClick = { onSelect(tile.label) },
            )
        }
        repeat(columns - tiles.size) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun MoodGenreTile(
    tile: CategoryTile,
    backCoverUrl: String?,
    frontCoverUrl: String?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    val miniShape = RoundedCornerShape(10.dp)
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()

    Box(
        modifier = modifier
            .height(98.dp)
            .clip(shape)
            .clipToBounds()
            .background(
                Brush.horizontalGradient(
                    colors = listOf(tile.startColor, tile.endColor),
                ),
            )
            .hoverable(interaction)
            .clickable(onClick = onClick),
    ) {
        if (hovered) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x14FFFFFF)),
            )
        }

        // Mochy signature tilted layered double-card collage (-10 deg back + +8 deg front)
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 10.dp)
                .width(98.dp)
                .height(82.dp),
            contentAlignment = Alignment.Center,
        ) {
            // Back mini-card tilted -10 degrees
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = 2.dp, y = (-4).dp)
                    .size(54.dp)
                    .graphicsLayer { rotationZ = -10f }
                    .shadow(
                        elevation = 8.dp,
                        shape = miniShape,
                        ambientColor = Color(0x99000000),
                        spotColor = Color(0x99000000),
                    )
                    .clip(miniShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(tile.backCardTop, tile.backCardBottom),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (!backCoverUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = backCoverUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(Color(0x28FFFFFF), Color.Transparent),
                                ),
                            ),
                    )
                    Icon(
                        imageVector = tile.backIcon,
                        contentDescription = null,
                        tint = Color(0x99FFFFFF),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            // Front mini-card tilted +8 degrees
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .offset(x = (-2).dp, y = 6.dp)
                    .size(58.dp)
                    .graphicsLayer { rotationZ = 8f }
                    .shadow(
                        elevation = 12.dp,
                        shape = miniShape,
                        ambientColor = Color(0xCC000000),
                        spotColor = Color(0xCC000000),
                    )
                    .clip(miniShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(tile.frontCardTop, tile.frontCardBottom),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (!frontCoverUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = frontCoverUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(0x22FFFFFF), Color(0x38000000)),
                                ),
                            ),
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(6.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.Start,
                    ) {
                        Icon(
                            imageVector = tile.icon,
                            contentDescription = null,
                            tint = Color(0xF0FFFFFF),
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = tile.label.uppercase(),
                            color = Color(0xD9FFFFFF),
                            fontSize = 6.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.4.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        Text(
            text = tile.label,
            color = StudioTextPrimary,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 19.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 16.dp, end = 108.dp),
        )
    }
}

@Composable
private fun SearchTrackRow(
    track: Track,
    wellColor: Color,
    hoverColor: Color,
    pillColor: Color,
    onPlay: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: (() -> Unit)?,
    onTrackMenu: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()

    val sourceTag = when {
        track.id.startsWith("mono_") -> "FLAC"
        else -> null
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (hovered) hoverColor else Color.Transparent)
            .hoverable(interaction)
            .clickable(onClick = onPlay)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(50.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(wellColor),
            contentAlignment = Alignment.Center,
        ) {
            if (!track.coverUrl.isNullOrBlank()) {
                AsyncImage(
                    model = com.softify.data.artwork.SpotifyArtworkUrls.toThumbnailUrl(track.coverUrl),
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
        Spacer(Modifier.width(14.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = track.title,
                color = StudioTextPrimary,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = listOfNotNull(
                        track.artist,
                        track.album?.takeIf { it.isNotBlank() },
                    ).joinToString(" · "),
                    color = StudioTextSecondary,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (sourceTag != null) {
                    val isFlac = sourceTag == "FLAC"
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isFlac) StudioLiveGreen.copy(alpha = 0.14f) else pillColor)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = sourceTag,
                            color = if (isFlac) StudioLiveGreen else StudioTextSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp,
                        )
                    }
                }
            }
        }
        if (track.durationMs > 0L) {
            Text(
                text = formatTrackDuration(track.durationMs),
                color = StudioTextMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                style = TextStyle(fontFeatureSettings = "tnum"),
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircleActionButton(
                icon = Icons.Rounded.Add,
                contentDescription = "Add to queue",
                background = pillColor,
                onClick = onAddToQueue,
            )
            if (onAddToPlaylist != null) {
                CircleActionButton(
                    icon = Icons.Rounded.PlaylistAdd,
                    contentDescription = "Add to playlist",
                    background = pillColor,
                    onClick = onAddToPlaylist,
                )
            }
            CircleActionButton(
                icon = Icons.Rounded.MoreHoriz,
                contentDescription = "Track options",
                background = pillColor,
                onClick = onTrackMenu,
            )
        }
    }
}

@Composable
private fun CircleActionButton(
    icon: ImageVector,
    contentDescription: String,
    background: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(background)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color(0xFFD1D1D9),
            modifier = Modifier.size(17.dp),
        )
    }
}

private fun formatTrackDuration(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}

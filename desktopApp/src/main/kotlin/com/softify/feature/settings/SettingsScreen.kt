package com.softify.feature.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.softify.core.design.SoftifyTokens
import com.softify.data.updater.ReleaseUpdate
import kotlinx.coroutines.launch

private const val APP_VERSION = "5.1.0-kmp"

private val MochyCardBg = Color(0xFF161616)
private val MochySearchBg = Color(0xFF1C1C1C)
private val MochyBorder = Color(0x1FFFFFFF)
private val MochyWell = Color(0xFF222226)
private val StatusGreen = Color(0xFF4ADE80)
private val StatusError = Color(0xFFFB7185)

private val AccentGreen = Color(0xFF4ADE80)
private val AccentTeal = Color(0xFF2DD4BF)
private val AccentPurple = Color(0xFFA78BFA)
private val AccentOrange = Color(0xFFFB923C)
private val AccentBlue = Color(0xFF60A5FA)

private enum class SettingsViewMode { GRID, LIST }

private data class RecommendationItem(
    val breadcrumb: String,
    val title: String,
    val subtitle: String,
    val accent: Color,
    val icon: ImageVector,
    val onClick: () -> Unit,
)

private enum class SettingId {
    AUDIO_LAB,
    PLAYBACK_ENGINE,
    AURORA_GLASS,
    LISTENING_INSIGHTS,
    UPDATES_ABOUT,
}

private data class SettingMeta(
    val id: SettingId,
    val group: String,
    val title: String,
    val subtitle: String,
    val searchKeywords: String,
    val icon: ImageVector,
    val tint: Color,
)

@Composable
fun SettingsScreen(
    auroraGlass: Boolean,
    rustEngineActive: Boolean,
    onToggleAuroraGlass: (Boolean) -> Unit,
    onOpenAudioLab: () -> Unit,
    onCheckUpdates: (suspend () -> ReleaseUpdate?)? = null,
    onOpenWrapped: () -> Unit = {},
) {
    val tokens = SoftifyTokens.current
    val cardColor = if (tokens.isGlass) tokens.card else MochyCardBg
    val borderColor = if (tokens.isGlass) tokens.glassBorder else MochyBorder
    val wellColor = if (tokens.isGlass) tokens.surfaceElevated else MochyWell

    val scope = rememberCoroutineScope()
    var searchQuery by remember { mutableStateOf("") }
    var viewMode by remember { mutableStateOf(SettingsViewMode.GRID) }

    var isCheckingUpdates by remember { mutableStateOf(false) }
    var updateStatus by remember { mutableStateOf<String?>(null) }
    var latestRelease by remember { mutableStateOf<ReleaseUpdate?>(null) }
    var notesExpanded by remember { mutableStateOf(false) }

    val triggerUpdateCheck: () -> Unit = {
        val checker = onCheckUpdates
        if (checker != null && !isCheckingUpdates) {
            scope.launch {
                isCheckingUpdates = true
                updateStatus = "Checking GitHub Releases..."
                val rel = checker()
                latestRelease = rel
                updateStatus = if (rel != null) {
                    "Latest release: ${rel.tag}"
                } else {
                    "No releases published yet"
                }
                isCheckingUpdates = false
            }
        }
    }

    val recommendations = remember(auroraGlass, onCheckUpdates != null, isCheckingUpdates) {
        listOf(
            RecommendationItem(
                breadcrumb = "settings/audio lab",
                title = "Tune your soundstage",
                subtitle = "10-band EQ, 3D Sims, 8D orbit & Reverb presets",
                accent = AccentGreen,
                icon = Icons.Rounded.Equalizer,
                onClick = onOpenAudioLab,
            ),
            RecommendationItem(
                breadcrumb = "settings/appearance",
                title = if (auroraGlass) "AMOLED pure black" else "Try Aurora Glass",
                subtitle = if (auroraGlass) {
                    "Switch to #000000 hairline cards"
                } else {
                    "Enable translucent glass over #0E0E11 canvas"
                },
                accent = AccentPurple,
                icon = Icons.Rounded.Palette,
                onClick = { onToggleAuroraGlass(!auroraGlass) },
            ),
            RecommendationItem(
                breadcrumb = "settings/updates",
                title = "Softify KMP $APP_VERSION",
                subtitle = if (onCheckUpdates != null) {
                    "Check GitHub Releases for newer builds"
                } else {
                    "Kotlin + Compose Multiplatform build"
                },
                accent = AccentBlue,
                icon = Icons.Rounded.SystemUpdateAlt,
                onClick = {
                    if (onCheckUpdates != null) triggerUpdateCheck()
                },
            ),
        )
    }

    val query = searchQuery.trim().lowercase()
    fun matches(vararg fields: String): Boolean {
        if (query.isEmpty()) return true
        return fields.any { it.lowercase().contains(query) }
    }

    val filteredRecommendations = recommendations.filter {
        matches(it.breadcrumb, it.title, it.subtitle)
    }

    val audioItems = listOf(
        SettingMeta(
            id = SettingId.AUDIO_LAB,
            group = "Audio Stuff",
            title = "Audio Lab",
            subtitle = "EQ, 3D Sims, 8D, reverb & FLAC",
            searchKeywords = "equalizer dsp fx spatial reverb crossmix flac monochrome dac",
            icon = Icons.Rounded.Equalizer,
            tint = AccentGreen,
        ),
        SettingMeta(
            id = SettingId.PLAYBACK_ENGINE,
            group = "Audio Stuff",
            title = "Playback & Engine",
            subtitle = if (rustEngineActive) "sfy-audio · sfy-dsp" else "Native library missing",
            searchKeywords = "rust native engine audio playback active offline status",
            icon = Icons.Rounded.Memory,
            tint = if (rustEngineActive) AccentTeal else StatusError,
        ),
    ).filter { matches(it.group, it.title, it.subtitle, it.searchKeywords) }

    val behaviourItems = listOf(
        SettingMeta(
            id = SettingId.AURORA_GLASS,
            group = "App Behaviour and looks",
            title = "Aurora Glass",
            subtitle = if (auroraGlass) "Translucent glass theme" else "Pure AMOLED #000000",
            searchKeywords = "theme appearance look glass amoled dark translucent",
            icon = Icons.Rounded.Palette,
            tint = AccentPurple,
        ),
        SettingMeta(
            id = SettingId.LISTENING_INSIGHTS,
            group = "App Behaviour and looks",
            title = "Listening Insights",
            subtitle = "Top artists, tracks & stats",
            searchKeywords = "insights wrapped stats history listening analytics",
            icon = Icons.Rounded.AutoAwesome,
            tint = AccentOrange,
        ),
    ).filter { matches(it.group, it.title, it.subtitle, it.searchKeywords) }

    val updateItemVisible = matches(
        "Updates & About",
        "Softify KMP",
        APP_VERSION,
        "Check for Updates",
        "release notes about version github",
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.background),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        // Bold "Settings" header + #1C1C1C "Search settings" bar
        item {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    text = "Settings",
                    color = Color.White,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                )
                SettingsSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    bgColor = if (tokens.isGlass) tokens.surfaceElevated else MochySearchBg,
                    borderColor = borderColor,
                )
            }
        }

        // Recommendations horizontal carousel with route breadcrumbs
        if (filteredRecommendations.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Recommendations",
                        color = tokens.textSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 2.dp),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        filteredRecommendations.forEach { rec ->
                            RecommendationCard(
                                item = rec,
                                cardColor = cardColor,
                                borderColor = borderColor,
                                wellColor = wellColor,
                            )
                        }
                    }
                }
            }
        }

        // Group 1: Audio Stuff
        if (audioItems.isNotEmpty()) {
            item {
                SettingsSectionHeader("Audio Stuff", tokens.textSecondary)
                Spacer(Modifier.height(10.dp))
                if (viewMode == SettingsViewMode.GRID) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        audioItems.forEach { meta ->
                            BentoSettingCard(
                                meta = meta,
                                cardColor = cardColor,
                                borderColor = borderColor,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    if (meta.id == SettingId.AUDIO_LAB) onOpenAudioLab()
                                },
                                badge = {
                                    if (meta.id == SettingId.AUDIO_LAB) {
                                        Icon(
                                            imageVector = Icons.Rounded.ChevronRight,
                                            contentDescription = null,
                                            tint = Color(0xFF9E9E9E),
                                            modifier = Modifier.size(18.dp),
                                        )
                                    } else {
                                        EngineStatusBadge(active = rustEngineActive)
                                    }
                                },
                            )
                        }
                        if (audioItems.size == 1) Spacer(Modifier.weight(1f))
                    }
                } else {
                    GroupedListSurface(cardColor = cardColor, borderColor = borderColor) {
                        audioItems.forEachIndexed { index, meta ->
                            ListSettingRow(
                                meta = meta,
                                wellColor = wellColor,
                                onClick = {
                                    if (meta.id == SettingId.AUDIO_LAB) onOpenAudioLab()
                                },
                                trailing = {
                                    if (meta.id == SettingId.AUDIO_LAB) {
                                        Icon(
                                            imageVector = Icons.Rounded.ChevronRight,
                                            contentDescription = null,
                                            tint = Color(0xFF9E9E9E),
                                            modifier = Modifier.size(18.dp),
                                        )
                                    } else {
                                        EngineStatusBadge(active = rustEngineActive)
                                    }
                                },
                            )
                            if (index < audioItems.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    thickness = 1.dp,
                                    color = borderColor,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Group 2: App Behaviour and looks
        if (behaviourItems.isNotEmpty()) {
            item {
                SettingsSectionHeader("App Behaviour and looks", tokens.textSecondary)
                Spacer(Modifier.height(10.dp))
                if (viewMode == SettingsViewMode.GRID) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        behaviourItems.forEach { meta ->
                            BentoSettingCard(
                                meta = meta,
                                cardColor = cardColor,
                                borderColor = borderColor,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    when (meta.id) {
                                        SettingId.AURORA_GLASS -> onToggleAuroraGlass(!auroraGlass)
                                        SettingId.LISTENING_INSIGHTS -> onOpenWrapped()
                                        else -> {}
                                    }
                                },
                                badge = {
                                    if (meta.id == SettingId.AURORA_GLASS) {
                                        WhitePillToggle(
                                            checked = auroraGlass,
                                            onToggle = { onToggleAuroraGlass(!auroraGlass) },
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.ChevronRight,
                                            contentDescription = null,
                                            tint = Color(0xFF9E9E9E),
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                },
                            )
                        }
                        if (behaviourItems.size == 1) Spacer(Modifier.weight(1f))
                    }
                } else {
                    GroupedListSurface(cardColor = cardColor, borderColor = borderColor) {
                        behaviourItems.forEachIndexed { index, meta ->
                            ListSettingRow(
                                meta = meta,
                                wellColor = wellColor,
                                onClick = {
                                    when (meta.id) {
                                        SettingId.AURORA_GLASS -> onToggleAuroraGlass(!auroraGlass)
                                        SettingId.LISTENING_INSIGHTS -> onOpenWrapped()
                                        else -> {}
                                    }
                                },
                                trailing = {
                                    if (meta.id == SettingId.AURORA_GLASS) {
                                        WhitePillToggle(
                                            checked = auroraGlass,
                                            onToggle = { onToggleAuroraGlass(!auroraGlass) },
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.ChevronRight,
                                            contentDescription = null,
                                            tint = Color(0xFF9E9E9E),
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                },
                            )
                            if (index < behaviourItems.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    thickness = 1.dp,
                                    color = borderColor,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Group 3: Updates & About
        if (updateItemVisible) {
            item {
                SettingsSectionHeader("Updates & About", tokens.textSecondary)
                Spacer(Modifier.height(10.dp))
                UpdatesAndAboutCard(
                    cardColor = cardColor,
                    borderColor = borderColor,
                    wellColor = wellColor,
                    isGrid = viewMode == SettingsViewMode.GRID,
                    onCheckUpdates = onCheckUpdates,
                    isChecking = isCheckingUpdates,
                    updateStatus = updateStatus,
                    latestRelease = latestRelease,
                    notesExpanded = notesExpanded,
                    onTriggerCheck = triggerUpdateCheck,
                    onToggleNotes = { notesExpanded = !notesExpanded },
                )
            }
        }

        // Empty search state
        if (filteredRecommendations.isEmpty() && audioItems.isEmpty() && behaviourItems.isEmpty() && !updateItemVisible) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(cardColor)
                        .border(1.dp, borderColor, RoundedCornerShape(20.dp))
                        .padding(vertical = 32.dp, horizontal = 20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "No settings match \"$searchQuery\"",
                        color = tokens.textSecondary,
                        fontSize = 13.sp,
                    )
                }
            }
        }

        // Bottom "view": Grid / List toggle
        item {
            Spacer(Modifier.height(4.dp))
            ViewModeToggleBar(
                viewMode = viewMode,
                cardColor = cardColor,
                borderColor = borderColor,
                onSelect = { viewMode = it },
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun SettingsSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    bgColor: Color,
    borderColor: Color,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = Color(0xFF8E8E93),
            modifier = Modifier.size(19.dp),
        )
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(
                    text = "Search settings",
                    color = Color(0xFF8E8E93),
                    fontSize = 14.sp,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                cursorBrush = SolidColor(Color.White),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Clear search",
                tint = Color(0xFF8E8E93),
                modifier = Modifier
                    .size(18.dp)
                    .clickable { onQueryChange("") },
            )
        }
    }
}

@Composable
private fun SettingsSectionHeader(title: String, color: Color) {
    Text(
        text = title,
        color = color,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 2.dp),
    )
}

@Composable
private fun RecommendationCard(
    item: RecommendationItem,
    cardColor: Color,
    borderColor: Color,
    wellColor: Color,
) {
    Box(
        modifier = Modifier
            .width(248.dp)
            .height(108.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(cardColor)
            .border(1.dp, borderColor, RoundedCornerShape(20.dp))
            .clickable(onClick = item.onClick),
    ) {
        // Oversized muted edge-bleeding vector icon
        Icon(
            imageVector = item.icon,
            contentDescription = null,
            tint = item.accent,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 18.dp, y = 18.dp)
                .size(84.dp)
                .alpha(0.14f),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(wellColor)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = item.breadcrumb,
                        color = item.accent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = Color(0xFF8E8E93),
                    modifier = Modifier.size(16.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = item.title,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = item.subtitle,
                    color = Color(0xFF9E9E9E),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun BentoSettingCard(
    meta: SettingMeta,
    cardColor: Color,
    borderColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    badge: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .height(126.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(cardColor)
            .border(1.dp, borderColor, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
    ) {
        // Oversized muted colored icon bleeding off bottom-right corner
        Icon(
            imageVector = meta.icon,
            contentDescription = null,
            tint = meta.tint,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 20.dp, y = 20.dp)
                .size(96.dp)
                .alpha(0.20f),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(meta.tint.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = meta.icon,
                        contentDescription = null,
                        tint = meta.tint,
                        modifier = Modifier.size(18.dp),
                    )
                }
                badge()
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = meta.title,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = meta.subtitle,
                    color = Color(0xFF9E9E9E),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun GroupedListSurface(
    cardColor: Color,
    borderColor: Color,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cardColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column { content() }
    }
}

@Composable
private fun ListSettingRow(
    meta: SettingMeta,
    wellColor: Color,
    onClick: () -> Unit,
    trailing: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(wellColor),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = meta.icon,
                contentDescription = null,
                tint = meta.tint,
                modifier = Modifier.size(19.dp),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = meta.title,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = meta.subtitle,
                color = Color(0xFF9E9E9E),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        trailing()
    }
}

@Composable
private fun EngineStatusBadge(active: Boolean) {
    val color = if (active) StatusGreen else StatusError
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = if (active) "ACTIVE" else "OFFLINE",
            color = color,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp,
        )
    }
}

@Composable
private fun UpdatesAndAboutCard(
    cardColor: Color,
    borderColor: Color,
    wellColor: Color,
    isGrid: Boolean,
    onCheckUpdates: (suspend () -> ReleaseUpdate?)?,
    isChecking: Boolean,
    updateStatus: String?,
    latestRelease: ReleaseUpdate?,
    notesExpanded: Boolean,
    onTriggerCheck: () -> Unit,
    onToggleNotes: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(cardColor)
            .border(1.dp, borderColor, RoundedCornerShape(20.dp)),
    ) {
        if (isGrid) {
            Icon(
                imageVector = Icons.Rounded.SystemUpdateAlt,
                contentDescription = null,
                tint = AccentBlue,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 24.dp, y = 24.dp)
                    .size(110.dp)
                    .alpha(0.14f),
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(AccentBlue.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = AccentBlue,
                        modifier = Modifier.size(19.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Softify KMP",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(StatusGreen.copy(alpha = 0.14f))
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = APP_VERSION,
                                color = StatusGreen,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Text(
                        text = updateStatus ?: "Kotlin + Compose Multiplatform · GitHub Releases",
                        color = Color(0xFF9E9E9E),
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (onCheckUpdates != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (isChecking) wellColor else Color.White)
                            .clickable(enabled = !isChecking, onClick = onTriggerCheck)
                            .padding(horizontal = 13.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isChecking) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                color = Color.White,
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Text(
                                text = if (latestRelease != null) "Recheck" else "Check for Updates",
                                color = Color.Black,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            if (latestRelease != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(wellColor)
                        .border(1.dp, borderColor, RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onToggleNotes),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(AccentBlue.copy(alpha = 0.18f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    text = latestRelease.tag,
                                    color = AccentBlue,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Text(
                                text = "Release notes",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Icon(
                            imageVector = if (notesExpanded) {
                                Icons.Rounded.KeyboardArrowUp
                            } else {
                                Icons.Rounded.KeyboardArrowDown
                            },
                            contentDescription = if (notesExpanded) "Collapse notes" else "Expand notes",
                            tint = Color(0xFF9E9E9E),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    AnimatedVisibility(visible = notesExpanded) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = latestRelease.notes.ifBlank { "No release notes provided for this build." },
                                color = Color(0xFFB5B5BE),
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                            )
                            if (latestRelease.url.isNotBlank()) {
                                Text(
                                    text = latestRelease.url,
                                    color = AccentBlue,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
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
private fun ViewModeToggleBar(
    viewMode: SettingsViewMode,
    cardColor: Color,
    borderColor: Color,
    onSelect: (SettingsViewMode) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "view",
            color = Color(0xFF8E8E93),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(start = 4.dp),
        )
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(cardColor)
                .border(1.dp, borderColor, RoundedCornerShape(50))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ViewModeChip(
                label = "Grid",
                icon = Icons.Rounded.GridView,
                selected = viewMode == SettingsViewMode.GRID,
                onClick = { onSelect(SettingsViewMode.GRID) },
            )
            ViewModeChip(
                label = "List",
                icon = Icons.Rounded.ViewAgenda,
                selected = viewMode == SettingsViewMode.LIST,
                onClick = { onSelect(SettingsViewMode.LIST) },
            )
        }
    }
}

@Composable
private fun ViewModeChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val bg by animateColorAsState(
        targetValue = if (selected) Color.White else Color.Transparent,
        animationSpec = tween(160),
    )
    val fg by animateColorAsState(
        targetValue = if (selected) Color(0xFF0A0A0A) else Color(0xFF9E9E9E),
        animationSpec = tween(160),
    )
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = label,
            color = fg,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun WhitePillToggle(
    checked: Boolean,
    onToggle: () -> Unit,
) {
    val trackColor by animateColorAsState(
        targetValue = if (checked) Color.White else Color(0xFF2C2C32),
        animationSpec = tween(180),
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) Color.Black else Color(0xFFB5B5BE),
        animationSpec = tween(180),
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 23.dp else 3.dp,
        animationSpec = tween(180),
    )
    Box(
        modifier = Modifier
            .width(48.dp)
            .height(28.dp)
            .clip(RoundedCornerShape(50))
            .background(trackColor)
            .clickable(onClick = onToggle),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(22.dp)
                .clip(CircleShape)
                .background(thumbColor),
        )
    }
}

package com.softify.feature.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.softify.core.design.SoftifyTokens
import com.softify.core.model.Playlist

private val SidebarRailBg = Color(0xFF0C0C0F)
private val SidebarActivePill = Color(0xFF1C1C23)
private val SidebarHoverPill = Color(0xFF141418)
private val SidebarAddBg = Color(0xFF17171D)
private val SidebarAddHoverBg = Color(0xFF22222A)

enum class AppDestination(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    SEARCH("Search", Icons.Rounded.Search),
    LIBRARY("Library", Icons.Rounded.LibraryMusic),
    AUDIO_LAB("Audio Lab", Icons.Rounded.GraphicEq),
    SETTINGS("Settings", Icons.Rounded.Settings),
}

@Composable
fun DesktopSidebar(
    selected: AppDestination,
    onSelect: (AppDestination) -> Unit,
    playlists: List<Playlist> = emptyList(),
    onOpenPlaylist: (Playlist) -> Unit = {},
    onQuickCreatePlaylist: () -> Unit = {},
    onShowShortcuts: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val tokens = SoftifyTokens.current
    val railColor = if (tokens.isGlass) tokens.glass else SidebarRailBg

    Column(
        modifier = modifier
            .width(216.dp)
            .fillMaxHeight()
            .background(railColor)
            .padding(horizontal = 12.dp, vertical = 18.dp),
    ) {
        // Brand mark
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(tokens.textPrimary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = tokens.background,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = "Softify",
                color = tokens.textPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
            )
        }

        Spacer(Modifier.height(22.dp))

        // Primary navigation
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            for (dest in AppDestination.entries) {
                val active = dest == selected
                val interaction = remember { MutableInteractionSource() }
                val hovered by interaction.collectIsHoveredAsState()
                val bg = when {
                    active -> SidebarActivePill
                    hovered -> SidebarHoverPill
                    else -> Color.Transparent
                }
                val contentTint = when {
                    active -> tokens.textPrimary
                    hovered -> Color(0xFFD0D0D8)
                    else -> tokens.textSecondary
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(bg)
                        .hoverable(interaction)
                        .clickable { onSelect(dest) }
                        .padding(start = 6.dp, end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(16.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (active) tokens.textPrimary else Color.Transparent),
                    )
                    Spacer(Modifier.width(9.dp))
                    Icon(
                        imageVector = dest.icon,
                        contentDescription = dest.label,
                        tint = contentTint,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(11.dp))
                    Text(
                        text = dest.label,
                        color = contentTint,
                        fontSize = 13.5.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Spacer(Modifier.height(26.dp))

        // Playlists header
        val addInteraction = remember { MutableInteractionSource() }
        val addHovered by addInteraction.collectIsHoveredAsState()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "PLAYLISTS",
                color = tokens.textMuted,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.2.sp,
            )
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (addHovered) SidebarAddHoverBg else SidebarAddBg)
                    .hoverable(addInteraction)
                    .clickable { onQuickCreatePlaylist() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "New Playlist",
                    tint = if (addHovered) tokens.textPrimary else tokens.textSecondary,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        // Scrollable playlists
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (playlists.isEmpty()) {
                item {
                    val emptyInteraction = remember { MutableInteractionSource() }
                    val emptyHovered by emptyInteraction.collectIsHoveredAsState()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (emptyHovered) tokens.surfaceElevated else tokens.card)
                            .hoverable(emptyInteraction)
                            .clickable { onQuickCreatePlaylist() }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "No playlists yet",
                            color = tokens.textSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "Click + to create one",
                            color = tokens.textMuted,
                            fontSize = 11.sp,
                        )
                    }
                }
            } else {
                items(playlists) { pl ->
                    val rowInteraction = remember { MutableInteractionSource() }
                    val rowHovered by rowInteraction.collectIsHoveredAsState()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (rowHovered) SidebarHoverPill else Color.Transparent)
                            .hoverable(rowInteraction)
                            .clickable { onOpenPlaylist(pl) }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (rowHovered) tokens.surfaceElevated else tokens.card),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QueueMusic,
                                contentDescription = null,
                                tint = if (rowHovered) tokens.textSecondary else tokens.textMuted,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                        Spacer(Modifier.width(9.dp))
                        Text(
                            text = pl.name,
                            color = if (rowHovered) tokens.textPrimary else tokens.textSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Subtle keyboard shortcut pill
        val hintInteraction = remember { MutableInteractionSource() }
        val hintHovered by hintInteraction.collectIsHoveredAsState()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(if (hintHovered) tokens.surfaceElevated else tokens.card)
                .hoverable(hintInteraction)
                .clickable { onShowShortcuts() }
                .padding(horizontal = 10.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Space · ← → · F1",
                color = if (hintHovered) tokens.textSecondary else tokens.textMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.4.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

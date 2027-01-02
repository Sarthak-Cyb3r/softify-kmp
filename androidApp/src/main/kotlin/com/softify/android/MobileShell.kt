package com.softify.android

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.softify.data.artwork.SpotifyArtworkUrls
import com.softify.playback.PlaybackUiState

private val FloatingMiniBg = Color(0xFF16161C)
private val FloatingNavBg = Color(0xFF111116)
private val NavIndicatorBg = Color(0xFF272730)
private val ArtworkPlaceholderBg = Color(0xFF22222A)
private val PrimaryTextColor = Color(0xFFF5F5F7)
private val MiniArtistColor = Color(0xFF9A9AA3)
private val NavInactiveColor = Color(0xFF9A9AA3)

private val PrimaryNavTabs = listOf(
    MobileTab.HOME,
    MobileTab.SEARCH,
    MobileTab.LIBRARY,
    MobileTab.SETTINGS,
)

enum class MobileTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    SEARCH("Search", Icons.Rounded.Search),
    LIBRARY("Library", Icons.Rounded.LibraryMusic),
    AUDIO_LAB("Lab", Icons.Rounded.GraphicEq),
    SETTINGS("Settings", Icons.Rounded.Settings),
}

private fun MobileTab.outlinedIcon(): ImageVector = when (this) {
    MobileTab.HOME -> Icons.Outlined.Home
    MobileTab.SEARCH -> Icons.Outlined.Search
    MobileTab.LIBRARY -> Icons.Outlined.LibraryMusic
    MobileTab.AUDIO_LAB -> Icons.Outlined.GraphicEq
    MobileTab.SETTINGS -> Icons.Outlined.Settings
}

@Composable
fun MobileMiniPlayer(
    state: PlaybackUiState,
    onOpenFullPlayer: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onToggleLike: () -> Unit = {},
) {
    val track = state.currentTrack ?: return

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 10.dp, end = 10.dp, bottom = 8.dp)
            .height(64.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(FloatingMiniBg)
            .semantics {
                contentDescription = "Open player: ${track.title} by ${track.artist}"
            }
            .clickable(role = Role.Button) { onOpenFullPlayer() },
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 9.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Square-rounded 46dp album artwork
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(ArtworkPlaceholderBg),
                contentAlignment = Alignment.Center,
            ) {
                val coverUrl = track.coverUrl
                if (!coverUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = SpotifyArtworkUrls.toThumbnailUrl(coverUrl),
                        contentDescription = track.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    color = PrimaryTextColor,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee(),
                )
                Text(
                    text = track.artist,
                    color = MiniArtistColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Normal,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee(),
                )
            }

            Spacer(Modifier.width(4.dp))

            IconButton(
                onClick = onTogglePlay,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (state.isPlaying) "Pause" else "Play",
                    tint = PrimaryTextColor,
                    modifier = Modifier.size(28.dp),
                )
            }

            IconButton(
                onClick = onNext,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Next",
                    tint = PrimaryTextColor,
                    modifier = Modifier.size(28.dp),
                )
            }
        }
    }
}

@Composable
fun MobileBottomNav(
    selected: MobileTab,
    onSelect: (MobileTab) -> Unit,
) {
    val navTabs = PrimaryNavTabs
    val selectedIndex = navTabs.indexOf(selected)
    val pillSpring = spring<androidx.compose.ui.unit.Dp>(
        dampingRatio = 0.8f,
        stiffness = 300f,
    )
    val colorSpring = spring<Color>(
        dampingRatio = 0.8f,
        stiffness = 300f,
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .height(62.dp)
                .clip(RoundedCornerShape(32.dp))
                .background(FloatingNavBg)
                .padding(horizontal = 6.dp, vertical = 6.dp),
        ) {
            val tabWidth = maxWidth / navTabs.size
            val indicatorOffset by animateDpAsState(
                targetValue = tabWidth * selectedIndex.coerceAtLeast(0),
                animationSpec = pillSpring,
                label = "navSpringPillOffset",
            )

            // Soft dark-grey spring-animated rounded pill indicator
            if (selectedIndex >= 0) {
                Box(
                    modifier = Modifier
                        .offset(x = indicatorOffset)
                        .width(tabWidth)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(50))
                        .background(NavIndicatorBg),
                )
            }

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                navTabs.forEach { tab ->
                    val active = tab == selected
                    val iconColor by animateColorAsState(
                        targetValue = if (active) PrimaryTextColor else NavInactiveColor,
                        animationSpec = colorSpring,
                        label = "navContentColor",
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(50))
                            .semantics { contentDescription = tab.label }
                            .selectable(
                                selected = active,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Tab,
                                onClick = { onSelect(tab) },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (active) tab.icon else tab.outlinedIcon(),
                            contentDescription = null,
                            tint = iconColor,
                            modifier = Modifier.size(25.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MobileNavigationRail(
    selected: MobileTab,
    onSelect: (MobileTab) -> Unit,
) {
    val colorSpring = spring<Color>(
        dampingRatio = 0.8f,
        stiffness = 300f,
    )

    Box(
        modifier = Modifier
            .fillMaxHeight()
            .padding(start = 12.dp, top = 12.dp, bottom = 8.dp, end = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .width(76.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(28.dp))
                .background(FloatingNavBg)
                .padding(horizontal = 8.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PrimaryNavTabs.forEach { tab ->
                val active = tab == selected
                val bgColor by animateColorAsState(
                    targetValue = if (active) NavIndicatorBg else Color.Transparent,
                    animationSpec = colorSpring,
                    label = "railIndicatorColor",
                )
                val contentColor by animateColorAsState(
                    targetValue = if (active) PrimaryTextColor else NavInactiveColor,
                    animationSpec = colorSpring,
                    label = "railContentColor",
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(bgColor)
                        .semantics { contentDescription = tab.label }
                        .selectable(
                            selected = active,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Tab,
                            onClick = { onSelect(tab) },
                        )
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = if (active) tab.icon else tab.outlinedIcon(),
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = tab.label,
                        color = contentColor,
                        fontSize = 10.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

package com.softify.feature.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.softify.data.updater.ReleaseUpdate
import kotlinx.coroutines.launch

private const val APP_VERSION = "5.1.0-kmp"
private const val BUILD_DATE = "12/31/26"

// Pure OLED Mochy-matched palette
private val DotMatrixBg = Color(0xFF000000)
private val DotColor = Color(0xFF151518)
private val WatermarkColor = Color(0xFF0E0E11)
private val SheetBg = Color(0xFF08080A)
private val CardBg = Color(0xFF141417)
private val ElevatedBg = Color(0xFF1C1C21)
private val PillBg = Color(0xFF222228)
private val TicketBg = Color(0xFF161618)
private val TicketStripBg = Color(0xFF222226)
private val AvatarBg = Color(0xFFDADAE0)
private val TextPrimary = Color(0xFFF5F5F7)
private val TextSecondary = Color(0xFF9A9AA3)
private val TextMuted = Color(0xFF63636D)
private val ToggleTrackOn = Color(0xFF5C5C66)
private val ToggleTrackOff = Color(0xFF242428)
private val ToggleThumbOff = Color(0xFF7A7A86)
private val LiveGreen = Color(0xFF4ADE80)
private val StatusError = Color(0xFFFB7185)

@Composable
fun SettingsScreen(
    auroraGlass: Boolean,
    rustEngineActive: Boolean,
    onToggleAuroraGlass: (Boolean) -> Unit,
    onOpenAudioLab: () -> Unit,
    onCheckUpdates: (suspend () -> ReleaseUpdate?)? = null,
    onOpenWrapped: () -> Unit = {},
    romanizeLyrics: Boolean = false,
    onToggleRomanizeLyrics: (Boolean) -> Unit = {},
    spotifyOnlyArtwork: Boolean = true,
    spotifyClientId: String = "",
    spotifyClientSecret: String = "",
    spotifyConnected: Boolean = false,
    onSpotifySettingsChange: (Boolean, String, String) -> Unit = { _, _, _ -> },
) {
    val scope = rememberCoroutineScope()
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
                    "Up to date ($APP_VERSION)"
                }
                isCheckingUpdates = false
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DotMatrixBg),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Pure OLED dot-matrix top header with giant faint watermark behind tilted ticket
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(254.dp)
                    .background(DotMatrixBg)
                    .clipToBounds(),
            ) {
                // Subtle dot-matrix grid
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val step = 16.dp.toPx()
                    val radius = 0.85.dp.toPx()
                    var y = step / 2f
                    while (y < size.height) {
                        var x = step / 2f
                        while (x < size.width) {
                            drawCircle(color = DotColor, radius = radius, center = Offset(x, y))
                            x += step
                        }
                        y += step
                    }
                }

                // Giant faint background "SOFTIFY" watermark (Mochy backdrop signature)
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "SOFTIFY",
                        color = WatermarkColor,
                        fontSize = 186.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 12.sp,
                        softWrap = false,
                        maxLines = 1,
                        modifier = Modifier
                            .requiredWidth(1200.dp)
                            .offset(y = (-6).dp),
                        textAlign = TextAlign.Center,
                    )
                }

                // Tilted (-2°) Member Ticket Card
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    SoftifyMemberTicket(
                        rustEngineActive = rustEngineActive,
                        version = APP_VERSION,
                        modifier = Modifier
                            .widthIn(max = 468.dp)
                            .fillMaxWidth()
                            .graphicsLayer { rotationZ = -2f },
                    )
                }

                // Subtle downward chevron centered above sheet
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = Color(0xFF4A4A54),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp)
                        .size(22.dp),
                )
            }

            // Rounded-top #08080A sheet matching settings_real.jpg
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .background(SheetBg),
                contentAlignment = Alignment.TopCenter,
            ) {
                val isWide = maxWidth >= 540.dp
                LazyColumn(
                    modifier = Modifier.widthIn(max = 880.dp).fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 26.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item(key = "header_actions") {
                        Text(
                            text = "What you want to do?",
                            color = TextPrimary,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.5).sp,
                        )
                    }

                    // 2 crisp squircle icon cards (Audio Lab & Listening stats)
                    item(key = "primary_tiles") {
                        if (isWide) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                SettingsActionTile(
                                    title = "Audio Lab",
                                    subtitle = "EQ, 3D Sims & lossless pass",
                                    icon = Icons.Rounded.Equalizer,
                                    onClick = onOpenAudioLab,
                                    modifier = Modifier.weight(1f),
                                )
                                SettingsActionTile(
                                    title = "Listening stats",
                                    subtitle = "Wrapped & play history",
                                    icon = Icons.Rounded.AutoGraph,
                                    onClick = onOpenWrapped,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                SettingsActionTile(
                                    title = "Audio Lab",
                                    subtitle = "EQ, 3D Sims & lossless pass",
                                    icon = Icons.Rounded.Equalizer,
                                    onClick = onOpenAudioLab,
                                )
                                SettingsActionTile(
                                    title = "Listening stats",
                                    subtitle = "Wrapped & play history",
                                    icon = Icons.Rounded.AutoGraph,
                                    onClick = onOpenWrapped,
                                )
                            }
                        }
                    }

                    // Full-width "Modules & Sources" banner card (opens Audio Lab)
                    item(key = "modules_card") {
                        ModulesBannerCard(
                            onClick = onOpenAudioLab,
                        )
                    }

                    // Lowercase "softify stuff" section matching "mochy stuff"
                    item(key = "section_softify_stuff") {
                        Text(
                            text = "softify stuff",
                            color = TextPrimary,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.4).sp,
                            modifier = Modifier.padding(top = 8.dp, start = 2.dp),
                        )
                    }

                    item(key = "aurora_glass_card") {
                        AuroraGlassCard(
                            auroraGlass = auroraGlass,
                            onToggleAuroraGlass = onToggleAuroraGlass,
                        )
                    }

                    item(key = "engine_status_card") {
                        EngineStatusCard(
                            rustEngineActive = rustEngineActive,
                        )
                    }

                    item(key = "now_playing_romanize_card") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                                .background(CardBg)
                                .padding(horizontal = 22.dp, vertical = 20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(PillBg),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LibraryMusic,
                                    contentDescription = null,
                                    tint = TextPrimary,
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Romanisation as the main line",
                                    color = TextPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "Transliterate Hindi, Punjabi, Bengali, Korean, Japanese & Cyrillic lyrics",
                                    color = TextSecondary,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            SettingsPillToggle(
                                checked = romanizeLyrics,
                                onCheckedChange = onToggleRomanizeLyrics,
                            )
                        }
                    }

                    // GitHub Releases card
                    item(key = "updates_card") {
                        val interactionSource = remember { MutableInteractionSource() }
                        val isHovered by interactionSource.collectIsHoveredAsState()
                        val cardColor by animateColorAsState(
                            targetValue = if (isHovered && onCheckUpdates != null && !isCheckingUpdates) ElevatedBg else CardBg,
                            animationSpec = tween(150),
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                                .background(cardColor)
                                .hoverable(interactionSource)
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = null,
                                    enabled = onCheckUpdates != null && !isCheckingUpdates,
                                    onClick = triggerUpdateCheck,
                                )
                                .padding(horizontal = 22.dp, vertical = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(PillBg),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SystemUpdateAlt,
                                        contentDescription = null,
                                        tint = TextPrimary,
                                        modifier = Modifier.size(21.dp),
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = "GitHub Releases",
                                        color = TextPrimary,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = updateStatus ?: "Version $APP_VERSION · Check for updates",
                                        color = TextSecondary,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (isCheckingUpdates) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = TextPrimary,
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = TextSecondary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }

                            val releaseNotes = latestRelease?.notes?.takeIf { it.isNotBlank() }
                            if (releaseNotes != null) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(PillBg)
                                        .clickable { notesExpanded = !notesExpanded }
                                        .padding(horizontal = 12.dp, vertical = 5.dp),
                                ) {
                                    Text(
                                        text = if (notesExpanded) "Hide release notes" else "Show release notes",
                                        color = TextPrimary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                AnimatedVisibility(visible = notesExpanded) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(Color(0xFF0C0C0F))
                                            .padding(14.dp),
                                    ) {
                                        Text(
                                            text = releaseNotes,
                                            color = TextSecondary,
                                            fontSize = 12.sp,
                                            lineHeight = 18.sp,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Quiet bottom version stamp
                    item(key = "footer_stamp") {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = TextMuted,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "Softify KMP $APP_VERSION · Obsidian OLED Build",
                                color = TextMuted,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModulesBannerCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val cardColor by animateColorAsState(
        targetValue = if (isHovered) ElevatedBg else CardBg,
        animationSpec = tween(150),
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(96.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(cardColor)
            .hoverable(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(PillBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.LibraryMusic,
                contentDescription = null,
                tint = TextPrimary,
                modifier = Modifier.size(26.dp),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = "Modules & Sources",
                color = TextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.4).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "Monochrome FLAC servers, DSP & AutoEq",
                color = TextSecondary,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = TextMuted,
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun AuroraGlassCard(
    auroraGlass: Boolean,
    onToggleAuroraGlass: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val cardColor by animateColorAsState(
        targetValue = if (isHovered) ElevatedBg else CardBg,
        animationSpec = tween(150),
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(cardColor)
            .hoverable(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = { onToggleAuroraGlass(!auroraGlass) },
            )
            .padding(horizontal = 22.dp, vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(PillBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Palette,
                contentDescription = null,
                tint = TextPrimary,
                modifier = Modifier.size(21.dp),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = "Aurora Glass",
                color = TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = if (auroraGlass) "Translucent depth active" else "Obsidian OLED active",
                color = TextSecondary,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        SettingsPillToggle(
            checked = auroraGlass,
            onCheckedChange = onToggleAuroraGlass,
        )
    }
}

@Composable
private fun EngineStatusCard(
    rustEngineActive: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(CardBg)
            .padding(horizontal = 22.dp, vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(PillBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Memory,
                contentDescription = null,
                tint = TextPrimary,
                modifier = Modifier.size(21.dp),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = "Playback & Engine",
                color = TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = if (rustEngineActive) "Rust sfy-audio · sfy-dsp" else "Native library unavailable",
                color = TextSecondary,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background((if (rustEngineActive) LiveGreen else StatusError).copy(alpha = 0.14f))
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (rustEngineActive) LiveGreen else StatusError),
            )
            Text(
                text = if (rustEngineActive) "LIVE" else "OFF",
                color = if (rustEngineActive) LiveGreen else StatusError,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
            )
        }
    }
}

@Composable
private fun SoftifyMemberTicket(
    rustEngineActive: Boolean,
    version: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(178.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(TicketBg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Main left body matching settings_real.jpg layout
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(horizontal = 24.dp, vertical = 18.dp),
        ) {
            // Top-left subtle Softify badge icon
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = TextSecondary,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .size(18.dp),
            )

            // Avatar + bold username + build/date row
            Row(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(86.dp)
                        .clip(CircleShape)
                        .background(AvatarBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "S",
                        color = TicketBg,
                        fontSize = 40.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-1).sp,
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Softify",
                        color = TextPrimary,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.6).sp,
                    )
                    Text(
                        text = "$version · $BUILD_DATE",
                        color = TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 2.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (rustEngineActive) LiveGreen else StatusError),
                        )
                        Text(
                            text = if (rustEngineActive) "Rust DSP Ready" else "Engine Offline",
                            color = if (rustEngineActive) LiveGreen else StatusError,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            // Bottom-right USR #SOFTIFY stamp
            Text(
                text = "USR #SOFTIFY",
                color = Color(0xFF7A7A86),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.8.sp,
                modifier = Modifier.align(Alignment.BottomEnd),
            )
        }

        // Scalloped perforated right ticket strip with repeating vertical "SOFTIFY"
        Box(
            modifier = Modifier
                .width(50.dp)
                .fillMaxHeight()
                .clipToBounds(),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val teeth = 9
                val stepY = size.height / teeth
                val depth = 6.dp.toPx()
                val path = Path().apply {
                    moveTo(depth, 0f)
                    for (i in 0 until teeth) {
                        val midY = i * stepY + stepY / 2f
                        val endY = (i + 1) * stepY
                        quadraticBezierTo(0f, midY, depth, endY)
                    }
                    lineTo(size.width, size.height)
                    lineTo(size.width, 0f)
                    close()
                }
                drawPath(path = path, color = TicketStripBg, style = Fill)
            }
            Text(
                text = "SOFTIFY   SOFTIFY   SOFTIFY   SOFTIFY   SOFTIFY",
                color = Color(0xFFF2F2F5),
                fontSize = 15.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 2.sp,
                softWrap = false,
                maxLines = 1,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .offset(x = 3.dp)
                    .requiredWidth(640.dp)
                    .rotate(-90f),
            )
        }
    }
}

@Composable
private fun SettingsActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val cardColor by animateColorAsState(
        targetValue = if (isHovered) ElevatedBg else CardBg,
        animationSpec = tween(150),
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(132.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(cardColor)
            .hoverable(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(20.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(PillBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = TextPrimary,
                modifier = Modifier.size(21.dp),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                color = TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                color = TextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SettingsPillToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val trackColor by animateColorAsState(
        targetValue = if (checked) ToggleTrackOn else ToggleTrackOff,
        animationSpec = tween(170),
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) Color(0xFFFFFFFF) else ToggleThumbOff,
        animationSpec = tween(170),
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 27.dp else 3.dp,
        animationSpec = tween(170),
    )
    Box(
        modifier = Modifier
            .size(width = 56.dp, height = 32.dp)
            .clip(RoundedCornerShape(50))
            .background(trackColor)
            .clickable { onCheckedChange(!checked) },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(26.dp)
                .clip(CircleShape)
                .background(thumbColor),
        )
    }
}

@Composable
private fun SpotifyArtworkSettingsCard(
    spotifyOnly: Boolean,
    clientId: String,
    clientSecret: String,
    connected: Boolean,
    onSave: (Boolean, String, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var cid by remember(clientId) { mutableStateOf(clientId) }
    var csec by remember(clientSecret) { mutableStateOf(clientSecret) }
    var expanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(CardBg)
            .padding(horizontal = 22.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().clickable { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(PillBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.LibraryMusic,
                    contentDescription = null,
                    tint = if (connected) LiveGreen else TextPrimary,
                    modifier = Modifier.size(21.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Spotify Cover Art",
                    color = TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (spotifyOnly) {
                        "Keyless Spotify Pathfinder · 640×640 CDN only (no API key needed)"
                    } else {
                        "Off · using provider artwork"
                    },
                    color = if (spotifyOnly) LiveGreen else TextSecondary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            SettingsPillToggle(
                checked = spotifyOnly,
                onCheckedChange = { onSave(it, cid, csec) },
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val fieldColors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedBorderColor = Color(0xFF6B6B76),
                    unfocusedBorderColor = Color(0xFF2D2D34),
                    focusedLabelColor = TextSecondary,
                    unfocusedLabelColor = TextMuted,
                    cursorColor = TextPrimary,
                )
                OutlinedTextField(
                    value = cid,
                    onValueChange = { cid = it },
                    label = { Text("Spotify Client ID", fontSize = 12.sp) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = csec,
                    onValueChange = { csec = it },
                    label = { Text("Spotify Client Secret", fontSize = 12.sp) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Uses official Client Credentials (no user login)",
                        color = TextMuted,
                        fontSize = 11.sp,
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFFFFFFFF))
                            .clickable {
                                onSave(spotifyOnly, cid.trim(), csec.trim())
                                expanded = false
                            }
                            .padding(horizontal = 18.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = "Save",
                            color = Color(0xFF000000),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

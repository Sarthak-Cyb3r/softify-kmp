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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.softify.data.updater.ReleaseUpdate
import kotlinx.coroutines.launch

private const val APP_VERSION = "5.1.0-kmp"

// Softify Studio Dark — obsidian borderless tonal palette
private val DotMatrixBg = Color(0xFF0D0D10)
private val DotColor = Color(0xFF1C1C22)
private val SheetBg = Color(0xFF09090B)
private val CardBg = Color(0xFF141418)
private val ElevatedBg = Color(0xFF1D1D24)
private val PillBg = Color(0xFF22222A)
private val TicketBg = Color(0xFF16161C)
private val TicketStripBg = Color(0xFF202028)
private val TextPrimary = Color(0xFFF5F5F7)
private val TextSecondary = Color(0xFF9A9AA3)
private val TextMuted = Color(0xFF63636D)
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
        // Subtle dot-matrix top band
        Canvas(modifier = Modifier.fillMaxWidth().height(260.dp)) {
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

        Column(modifier = Modifier.fillMaxSize()) {
            // Compact horizontal Softify Member / Engine Ticket Card over dot-matrix header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp, vertical = 28.dp),
                contentAlignment = Alignment.Center,
            ) {
                SoftifyMemberTicket(
                    rustEngineActive = rustEngineActive,
                    version = APP_VERSION,
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .fillMaxWidth()
                        .graphicsLayer { rotationZ = -0.6f },
                )
            }

            // Rounded obsidian sheet with balanced 2-column bento grid
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                    .background(SheetBg),
                contentAlignment = Alignment.TopCenter,
            ) {
                val isWide = maxWidth >= 640.dp
                LazyColumn(
                    modifier = Modifier.widthIn(max = 920.dp).fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 28.dp, vertical = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    item(key = "header_actions") {
                        Text(
                            text = "Studio & Preferences",
                            color = TextPrimary,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.5).sp,
                        )
                    }

                    // Primary 2-col tiles (Audio Lab & Listening stats)
                    item(key = "primary_tiles") {
                        if (isWide) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                SettingsActionTile(
                                    title = "Audio Lab",
                                    subtitle = "EQ, 3D Sims, 8D & lossless pass",
                                    icon = Icons.Rounded.Equalizer,
                                    onClick = onOpenAudioLab,
                                    modifier = Modifier.weight(1f),
                                )
                                SettingsActionTile(
                                    title = "Listening stats",
                                    subtitle = "Wrapped summary & play history",
                                    icon = Icons.Rounded.AutoGraph,
                                    onClick = onOpenWrapped,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                SettingsActionTile(
                                    title = "Audio Lab",
                                    subtitle = "EQ, 3D Sims, 8D & lossless pass",
                                    icon = Icons.Rounded.Equalizer,
                                    onClick = onOpenAudioLab,
                                )
                                SettingsActionTile(
                                    title = "Listening stats",
                                    subtitle = "Wrapped summary & play history",
                                    icon = Icons.Rounded.AutoGraph,
                                    onClick = onOpenWrapped,
                                )
                            }
                        }
                    }

                    // Secondary 2-col bento row (Aurora Glass & Playback & Engine)
                    item(key = "system_cards") {
                        if (isWide) {
                            Row(
                                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                AuroraGlassCard(
                                    auroraGlass = auroraGlass,
                                    onToggleAuroraGlass = onToggleAuroraGlass,
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                )
                                EngineStatusCard(
                                    rustEngineActive = rustEngineActive,
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                AuroraGlassCard(
                                    auroraGlass = auroraGlass,
                                    onToggleAuroraGlass = onToggleAuroraGlass,
                                )
                                EngineStatusCard(
                                    rustEngineActive = rustEngineActive,
                                )
                            }
                        }
                    }

                    item(key = "section_about") {
                        Text(
                            text = "Updates & About",
                            color = TextMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.4.sp,
                            modifier = Modifier.padding(top = 6.dp, start = 2.dp),
                        )
                    }

                    // Updates & About card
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
                                        text = updateStatus ?: "Version $APP_VERSION · Click to check for updates",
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
                                            .background(Color(0xFF0E0E12))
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
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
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
                                text = "Softify KMP $APP_VERSION · Obsidian Studio Build",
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
            .height(128.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(TicketBg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(horizontal = 24.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(TextPrimary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = TicketBg,
                    modifier = Modifier.size(30.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Softify",
                    color = TextPrimary,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.5).sp,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (rustEngineActive) LiveGreen else StatusError),
                    )
                    Text(
                        text = if (rustEngineActive) "Rust DSP Ready" else "Engine Offline",
                        color = if (rustEngineActive) LiveGreen else StatusError,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Text(
                    text = "BUILD $version",
                    color = TextMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.9.sp,
                )
            }
        }

        // Scalloped perforated right ticket strip
        Box(
            modifier = Modifier
                .width(52.dp)
                .fillMaxHeight(),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val teeth = 7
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
                text = "SOFTIFY",
                color = Color(0xFFD4D4DC),
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.6.sp,
                softWrap = false,
                maxLines = 1,
                modifier = Modifier
                    .wrapContentWidth(unbounded = true)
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
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(116.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(cardColor)
            .hoverable(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(PillBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = TextPrimary,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    color = TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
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
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = TextMuted,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun SettingsPillToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val trackColor by animateColorAsState(
        targetValue = if (checked) Color(0xFF565662) else PillBg,
        animationSpec = tween(170),
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) TextPrimary else Color(0xFF888894),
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

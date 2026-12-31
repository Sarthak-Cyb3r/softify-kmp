package com.softify.feature.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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

private val DotMatrixBg = Color(0xFF0D0D0E)
private val DotColor = Color(0xFF1E1E20)
private val SheetBg = Color(0xFF000000)
private val CardBg = Color(0xFF141416)
private val TicketBg = Color(0xFF18181A)
private val TicketStripBg = Color(0xFF232326)
private val TextPrimary = Color(0xFFFFFFFF)
private val TextSecondary = Color(0xFF8E8E93)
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
        // Subtle Mochy dot-matrix pattern across header backdrop
        Canvas(modifier = Modifier.fillMaxWidth().height(290.dp)) {
            val step = 14.dp.toPx()
            val radius = 1.2.dp.toPx()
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

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 36.dp),
        ) {
            // Iconic Softify Ticket Profile Card matching settings_real.jpg
            item(key = "profile_ticket") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 26.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    SoftifyMemberTicket(
                        rustEngineActive = rustEngineActive,
                        version = APP_VERSION,
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { rotationZ = -1.2f },
                    )
                }
            }

            // Pure #000000 rounded bottom sheet section
            item(key = "main_sheet") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                        .background(SheetBg)
                        .padding(horizontal = 24.dp, vertical = 26.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    Text(
                        text = "What you want to do?",
                        color = TextPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp,
                    )

                    // 2-col square borderless cards matching settings_real.jpg
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        SettingsActionTile(
                            title = "Audio Lab",
                            subtitle = "EQ, 3D, 8D & FLAC",
                            icon = Icons.Rounded.Equalizer,
                            onClick = onOpenAudioLab,
                            modifier = Modifier.weight(1f),
                        )
                        SettingsActionTile(
                            title = "Listening stats",
                            subtitle = "Wrapped & history",
                            icon = Icons.Rounded.AutoGraph,
                            onClick = onOpenWrapped,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    // Wide borderless banner card for Aurora Glass toggle
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(CardBg)
                            .clickable { onToggleAuroraGlass(!auroraGlass) }
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF222225)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = null,
                                tint = TextPrimary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "Aurora Glass",
                                color = TextPrimary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = if (auroraGlass) "Translucent depth active" else "Pure #000000 OLED active",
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

                    Spacer(Modifier.height(2.dp))

                    Text(
                        text = "softify stuff",
                        color = TextPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp,
                    )

                    // Playback & Rust engine status card
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(CardBg)
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF222225)),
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
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = if (rustEngineActive) {
                                    "Rust sfy-audio · sfy-dsp active"
                                } else {
                                    "Native library unavailable"
                                },
                                color = TextSecondary,
                                fontSize = 13.sp,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(if (rustEngineActive) LiveGreen else StatusError),
                        )
                    }

                    // Updates & About card
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(CardBg)
                            .clickable(enabled = onCheckUpdates != null && !isCheckingUpdates) {
                                triggerUpdateCheck()
                            }
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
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
                                    .background(Color(0xFF222225)),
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
                                    text = "Updates & About",
                                    color = TextPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = updateStatus ?: "Version $APP_VERSION · Tap to check releases",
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
                            Text(
                                text = if (notesExpanded) "Hide notes" else "Show release notes",
                                color = Color(0xFFE5E5EA),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { notesExpanded = !notesExpanded }
                                    .padding(vertical = 2.dp),
                            )
                            AnimatedVisibility(visible = notesExpanded) {
                                Text(
                                    text = releaseNotes,
                                    color = TextSecondary,
                                    fontSize = 12.sp,
                                    lineHeight = 18.sp,
                                )
                            }
                        }
                    }

                    // Bottom quiet version stamp
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = TextSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Softify KMP $APP_VERSION",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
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
            .height(142.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(TicketBg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(horizontal = 22.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Clean monochrome avatar circle
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFDCDCE0)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color(0xFF18181A),
                    modifier = Modifier.size(34.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Softify",
                    color = TextPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                )
                Text(
                    text = if (rustEngineActive) "Rust DSP Ready" else "Engine Offline",
                    color = if (rustEngineActive) LiveGreen else StatusError,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "BUILD $version",
                    color = TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.8.sp,
                )
            }
        }

        // Scalloped perforated right ticket edge matching settings_real.jpg
        Box(
            modifier = Modifier
                .width(50.dp)
                .fillMaxHeight(),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val teeth = 7
                val stepY = size.height / teeth
                val depth = 7.dp.toPx()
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
                color = Color(0xFFE5E5EA),
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 2.4.sp,
                modifier = Modifier.rotate(-90f),
                maxLines = 1,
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
    Column(
        modifier = modifier
            .height(126.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(CardBg)
            .clickable(onClick = onClick)
            .padding(18.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = TextPrimary,
            modifier = Modifier.size(26.dp),
        )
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
}

@Composable
private fun SettingsPillToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val trackColor by animateColorAsState(
        targetValue = if (checked) Color(0xFF636366) else Color(0xFF2C2C2E),
        animationSpec = tween(160),
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 24.dp else 0.dp,
        animationSpec = tween(160),
    )
    Box(
        modifier = Modifier
            .size(width = 56.dp, height = 32.dp)
            .clip(RoundedCornerShape(50))
            .background(trackColor)
            .clickable { onCheckedChange(!checked) }
            .padding(3.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(26.dp)
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}

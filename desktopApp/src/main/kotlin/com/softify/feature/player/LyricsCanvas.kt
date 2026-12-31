package com.softify.feature.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.softify.core.design.SoftifyTokens
import com.softify.core.model.SyncedLyrics
import kotlin.math.abs

private const val INSTRUMENTAL_GAP_MS = 8_000L
private const val INTRO_THRESHOLD_MS = 2_000L

@Composable
fun LyricsCanvas(
    lyrics: SyncedLyrics?,
    positionMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = SoftifyTokens.current
    val providerLabel = remember(lyrics) {
        lyrics?.let(::formatProviderBadge)
    }

    // Empty state
    if (lyrics == null || (lyrics.lines.isEmpty() && lyrics.plainLyrics.isNullOrBlank())) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color(0x18FFFFFF)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = tokens.textSecondary,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Text(
                    text = "No lyrics available",
                    color = tokens.textSecondary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                )
            }
        }
        return
    }

    // Plain lyrics fallback
    if (lyrics.lines.isEmpty()) {
        val plain = lyrics.plainLyrics.orEmpty().trim()
        Box(modifier = modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalFadeEdge()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 48.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                plain.split("\n").forEach { rawLine ->
                    val trimmed = rawLine.trim()
                    if (trimmed.isEmpty()) {
                        Spacer(Modifier.height(6.dp))
                    } else {
                        Text(
                            text = trimmed,
                            color = Color.White.copy(alpha = 0.80f),
                            fontSize = 21.sp,
                            lineHeight = 29.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                Spacer(Modifier.height(40.dp))
            }
            if (!providerLabel.isNullOrBlank()) {
                ProviderBadgePill(
                    label = providerLabel,
                    isSynced = false,
                    accentColor = tokens.accent,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 12.dp),
                )
            }
        }
        return
    }

    val lines = lyrics.lines
    val firstLineTs = lines.first().timestampMs
    val isInIntro = firstLineTs >= INTRO_THRESHOLD_MS && positionMs < firstLineTs - 250L
    val activeIdx = if (isInIntro) {
        -1
    } else {
        lines.indexOfLast { it.timestampMs <= positionMs + 180L }.coerceAtLeast(0)
    }

    val listState = rememberLazyListState()
    LaunchedEffect(activeIdx, isInIntro) {
        val targetItem = if (isInIntro) 0 else (activeIdx - 1).coerceAtLeast(0)
        listState.animateScrollToItem(targetItem)
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 24.dp,
                top = 68.dp,
                bottom = 88.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .verticalFadeEdge(),
        ) {
            if (isInIntro) {
                item(key = "intro_instrumental_dots") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(Color(0x1CFFFFFF), Color(0x08FFFFFF), Color.Transparent),
                                ),
                            )
                            .clickable { onSeek(0L) }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        InstrumentalDots(
                            isActive = true,
                            dotColor = Color.White,
                        )
                    }
                }
            }

            itemsIndexed(
                items = lines,
                key = { idx, line -> "${idx}_${line.timestampMs}" },
            ) { idx, line ->
                val isActive = idx == activeIdx
                val distance = if (activeIdx < 0) {
                    (idx + 1).coerceAtMost(4)
                } else {
                    abs(idx - activeIdx).coerceAtMost(4)
                }
                val isPlaceholder = isInstrumentalPlaceholder(line.text)

                val targetAlpha = when {
                    isActive -> 1f
                    distance == 1 -> 0.48f
                    distance == 2 -> 0.30f
                    else -> 0.26f
                }
                val targetScale = when {
                    isActive -> 1.0f
                    distance == 1 -> 0.94f
                    else -> 0.90f
                }
                val targetHighlightAlpha = if (isActive) 1f else 0f

                val animatedAlpha by animateFloatAsState(
                    targetValue = targetAlpha,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                )
                val animatedScale by animateFloatAsState(
                    targetValue = targetScale,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                )
                val animatedHighlight by animateFloatAsState(
                    targetValue = targetHighlightAlpha,
                    animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
                )

                // Check for instrumental gap >= 8s after this active line
                val nextLineTs = lines.getOrNull(idx + 1)?.timestampMs
                val gapMs = if (nextLineTs != null) nextLineTs - line.timestampMs else 0L
                val lineEndOffset = line.endMs?.let { (it - line.timestampMs).coerceAtLeast(1_200L) } ?: 3_500L
                val showGapDots = isActive &&
                    gapMs >= INSTRUMENTAL_GAP_MS &&
                    positionMs - line.timestampMs >= lineEndOffset &&
                    nextLineTs != null &&
                    positionMs < nextLineTs - 300L

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.12f * animatedHighlight),
                                        Color.White.copy(alpha = 0.05f * animatedHighlight),
                                        Color.Transparent,
                                    ),
                                ),
                            )
                            .border(
                                width = 1.dp,
                                color = Color.White.copy(alpha = 0.10f * animatedHighlight),
                                shape = RoundedCornerShape(14.dp),
                            )
                            .clickable { onSeek(line.timestampMs) }
                            .padding(horizontal = 14.dp, vertical = if (isActive) 10.dp else 6.dp)
                            .graphicsLayer {
                                alpha = animatedAlpha
                                scaleX = animatedScale
                                scaleY = animatedScale
                                transformOrigin = TransformOrigin(0f, 0.5f)
                            },
                    ) {
                        if (isPlaceholder) {
                            InstrumentalDots(
                                isActive = isActive,
                                dotColor = Color.White,
                            )
                        } else {
                            Text(
                                text = line.text.trim(),
                                style = TextStyle(
                                    color = Color.White,
                                    fontSize = if (isActive) 29.sp else 23.sp,
                                    lineHeight = if (isActive) 36.sp else 30.sp,
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                                    shadow = if (isActive) {
                                        Shadow(
                                            color = Color(0x66FFFFFF),
                                            offset = Offset.Zero,
                                            blurRadius = 18f,
                                        )
                                    } else {
                                        null
                                    },
                                ),
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = showGapDots && !isPlaceholder,
                        enter = fadeIn(tween(260)) + expandVertically(tween(260)),
                        exit = fadeOut(tween(200)) + shrinkVertically(tween(200)),
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(Color(0x18FFFFFF), Color.Transparent),
                                    ),
                                )
                                .clickable {
                                    if (nextLineTs != null) {
                                        onSeek(nextLineTs)
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                        ) {
                            InstrumentalDots(
                                isActive = true,
                                dotColor = Color.White,
                            )
                        }
                    }
                }
            }
        }

        if (!providerLabel.isNullOrBlank()) {
            ProviderBadgePill(
                label = providerLabel,
                isSynced = lyrics.isSynced,
                accentColor = tokens.accent,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 10.dp),
            )
        }
    }
}

@Composable
private fun InstrumentalDots(
    isActive: Boolean = true,
    dotColor: Color = Color.White,
) {
    if (!isActive) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(vertical = 8.dp),
        ) {
            repeat(3) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .alpha(0.42f)
                        .clip(CircleShape)
                        .background(dotColor),
                )
            }
        }
        return
    }

    val transition = rememberInfiniteTransition()
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(vertical = 8.dp),
    ) {
        repeat(3) { idx ->
            val phase by transition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(
                        durationMillis = 680,
                        delayMillis = idx * 180,
                        easing = FastOutSlowInEasing,
                    ),
                    repeatMode = RepeatMode.Reverse,
                ),
            )
            val dotAlpha = 0.28f + 0.72f * phase
            val dotScale = 0.78f + 0.30f * phase
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .graphicsLayer {
                        alpha = dotAlpha
                        scaleX = dotScale
                        scaleY = dotScale
                    }
                    .clip(CircleShape)
                    .background(dotColor),
            )
        }
    }
}

@Composable
private fun ProviderBadgePill(
    label: String,
    isSynced: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0x36141418))
            .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(if (isSynced) accentColor else Color(0x88FFFFFF)),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            color = Color(0xCCFFFFFF),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.2.sp,
        )
    }
}

private fun Modifier.verticalFadeEdge(): Modifier = this
    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    .drawWithContent {
        drawContent()
        drawRect(
            brush = Brush.verticalGradient(
                0f to Color.Transparent,
                0.10f to Color.Black,
                0.86f to Color.Black,
                1f to Color.Transparent,
            ),
            blendMode = BlendMode.DstIn,
        )
    }

private fun isInstrumentalPlaceholder(rawText: String): Boolean {
    val t = rawText.trim()
    if (t.isEmpty()) return true
    if (t.all { it == '.' || it == '…' || it == '•' || it == '·' || it == '♪' || it == '♫' || it == '♩' || it.isWhitespace() }) {
        return true
    }
    val lower = t.lowercase()
    return lower == "[instrumental]" || lower == "(instrumental)" || lower == "instrumental"
}

private fun formatProviderBadge(lyrics: SyncedLyrics): String {
    val raw = lyrics.providerName.trim()
    val isKinetic = raw.contains("Kinetic Paced", ignoreCase = true)
    val base = raw
        .replace("(Kinetic Paced)", "", ignoreCase = true)
        .replace("(Plain)", "", ignoreCase = true)
        .trim()

    return when {
        isKinetic -> if (base.isNotEmpty()) "$base · Kinetic Paced" else "Kinetic Paced"
        lyrics.isSynced && lyrics.lines.isNotEmpty() -> if (base.isNotEmpty()) "$base · Synced" else "Synced"
        lyrics.lines.isNotEmpty() -> if (base.isNotEmpty()) "$base · Kinetic Paced" else "Kinetic Paced"
        else -> if (base.isNotEmpty()) "$base · Plain" else "Plain"
    }
}

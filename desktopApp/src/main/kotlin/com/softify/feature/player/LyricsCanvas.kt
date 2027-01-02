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
import com.softify.core.design.LocalReduceMotion
import com.softify.core.design.SoftifyTokens
import com.softify.core.model.SyncedLyrics
import com.softify.data.lyrics.LyricsRomanizer
import kotlin.math.abs

private const val INSTRUMENTAL_GAP_MS = 8_000L
private const val INTRO_THRESHOLD_MS = 2_000L

@Composable
fun LyricsCanvas(
    lyrics: SyncedLyrics?,
    positionMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    romanizeAsMain: Boolean = false,
    offsetMs: Long = 0L,
) {
    val tokens = SoftifyTokens.current
    val effectivePosMs = (positionMs + offsetMs).coerceAtLeast(0L)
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
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Color(0x1AFFFFFF)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = Color(0xA8FFFFFF),
                        modifier = Modifier.size(24.dp),
                    )
                }
                Text(
                    text = "No lyrics available",
                    color = Color(0xA8FFFFFF),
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
                    .padding(start = 28.dp, end = 32.dp, top = 52.dp, bottom = 72.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                plain.split("\n").forEach { rawLine ->
                    val trimmed = rawLine.trim()
                    if (trimmed.isEmpty()) {
                        Spacer(Modifier.height(8.dp))
                    } else {
                        val needsRom = romanizeAsMain && LyricsRomanizer.needsRomanization(trimmed)
                        val primaryText = if (needsRom) LyricsRomanizer.romanize(trimmed) else trimmed
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = primaryText,
                                softWrap = true,
                                color = Color(0xCCFFFFFF),
                                fontSize = 25.sp,
                                lineHeight = 34.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.2).sp,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            if (needsRom) {
                                Text(
                                    text = trimmed,
                                    softWrap = true,
                                    color = Color(0x70FFFFFF),
                                    fontSize = 14.sp,
                                    lineHeight = 20.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(56.dp))
            }
            if (!providerLabel.isNullOrBlank()) {
                ProviderBadgePill(
                    label = providerLabel,
                    isSynced = false,
                    accentColor = tokens.accent,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(end = 32.dp, top = 4.dp),
                )
            }
        }
        return
    }

    val lines = lyrics.lines
    val firstLineTs = lines.first().timestampMs
    val isInIntro = firstLineTs >= INTRO_THRESHOLD_MS && effectivePosMs < firstLineTs - 250L
    val activeIdx = if (isInIntro) {
        -1
    } else {
        lines.indexOfLast { it.timestampMs <= effectivePosMs + 180L }.coerceAtLeast(0)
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
                start = 28.dp,
                end = 32.dp,
                top = 52.dp,
                bottom = 72.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(24.dp),
            modifier = Modifier
                .fillMaxSize()
                .verticalFadeEdge(),
        ) {
            if (isInIntro) {
                item(key = "intro_instrumental_dots") {
                    Box(
                        modifier = Modifier
                            .clickable { onSeek(0L) }
                            .padding(vertical = 6.dp),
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

                // Luminous translucent white neighbors over the vibrant album-tinted backdrop
                val targetAlpha = when {
                    isActive -> 1.0f
                    distance == 1 -> 0.60f
                    distance == 2 -> 0.44f
                    distance == 3 -> 0.32f
                    else -> 0.22f
                }
                val targetScale = when {
                    isActive -> 1.0f
                    distance == 1 -> 0.98f
                    else -> 0.96f
                }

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

                val nextLineTs = lines.getOrNull(idx + 1)?.timestampMs
                val gapMs = if (nextLineTs != null) nextLineTs - line.timestampMs else 0L
                val lineEndOffset = line.endMs?.let { (it - line.timestampMs).coerceAtLeast(1_200L) } ?: 3_500L
                val showGapDots = isActive &&
                    gapMs >= INSTRUMENTAL_GAP_MS &&
                    effectivePosMs - line.timestampMs >= lineEndOffset &&
                    nextLineTs != null &&
                    effectivePosMs < nextLineTs - 300L

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSeek(line.timestampMs) }
                            .padding(vertical = 2.dp)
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
                            val rawText = line.text.trim()
                            val needsRom = romanizeAsMain && LyricsRomanizer.needsRomanization(rawText)
                            val primaryText = if (needsRom) LyricsRomanizer.romanize(rawText) else rawText
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = primaryText,
                                    softWrap = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    style = TextStyle(
                                        color = Color.White,
                                        fontSize = if (isActive) 31.sp else 26.sp,
                                        lineHeight = if (isActive) 40.sp else 34.sp,
                                        fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.Bold,
                                        letterSpacing = if (isActive) (-0.4).sp else (-0.2).sp,
                                        shadow = if (isActive) {
                                            Shadow(
                                                color = Color(0x42FFFFFF),
                                                offset = Offset.Zero,
                                                blurRadius = 20f,
                                            )
                                        } else {
                                            null
                                        },
                                    ),
                                )
                                if (needsRom) {
                                    Text(
                                        text = rawText,
                                        softWrap = true,
                                        modifier = Modifier.fillMaxWidth(),
                                        style = TextStyle(
                                            color = Color(0x88FFFFFF),
                                            fontSize = if (isActive) 15.sp else 13.sp,
                                            lineHeight = if (isActive) 21.sp else 18.sp,
                                            fontWeight = FontWeight.Medium,
                                        ),
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = showGapDots && !isPlaceholder,
                        enter = fadeIn(tween(260)) + expandVertically(tween(260)),
                        exit = fadeOut(tween(200)) + shrinkVertically(tween(200)),
                    ) {
                        Box(
                            modifier = Modifier
                                .clickable {
                                    if (nextLineTs != null) {
                                        onSeek(nextLineTs)
                                    }
                                }
                                .padding(vertical = 4.dp),
                        ) {
                            InstrumentalDots(
                                isActive = true,
                                dotColor = Color.White,
                            )
                        }
                    }
                }
            }

            item(key = "bottom_breathing_room") {
                Spacer(Modifier.height(40.dp))
            }
        }

        if (!providerLabel.isNullOrBlank()) {
            ProviderBadgePill(
                label = providerLabel,
                isSynced = lyrics.isSynced,
                accentColor = tokens.accent,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 32.dp, top = 12.dp),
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
            modifier = Modifier.padding(vertical = 6.dp),
        ) {
            repeat(3) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .alpha(0.38f)
                        .clip(CircleShape)
                        .background(dotColor),
                )
            }
        }
        return
    }

    val reduceMotion = LocalReduceMotion.current
    if (reduceMotion) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(vertical = 6.dp),
        ) {
            repeat(3) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .alpha(0.72f)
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
        modifier = Modifier.padding(vertical = 6.dp),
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
            val dotScale = 0.84f + 0.28f * phase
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
            .background(Color(0x22FFFFFF))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(if (isSynced) accentColor else Color(0x99FFFFFF)),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            color = Color(0xD8FFFFFF),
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
                0.00f to Color.Transparent,
                0.08f to Color.Black,
                0.86f to Color.Black,
                1.00f to Color.Transparent,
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

package com.softify.feature.extras

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.softify.playback.PlaybackUiState
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
fun ScreensaverScreen(
    state: PlaybackUiState,
    onDismiss: () -> Unit,
) {
    val formatter = remember { DateTimeFormatter.ofPattern("HH:mm") }
    var clock by remember { mutableStateOf(LocalTime.now().format(formatter)) }

    LaunchedEffect(Unit) {
        while (true) {
            clock = LocalTime.now().format(formatter)
            delay(15_000L)
        }
    }

    val track = state.currentTrack
    val activeLine = state.lyrics?.lines?.lastOrNull { it.timestampMs <= state.positionMs }?.text

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable { onDismiss() }
            .padding(48.dp),
    ) {
        Text(
            text = clock,
            color = Color(0x55FFFFFF),
            fontSize = 72.sp,
            fontWeight = FontWeight.Light,
            modifier = Modifier.align(Alignment.TopCenter),
        )

        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (!track?.coverUrl.isNullOrBlank()) {
                AsyncImage(
                    model = track?.coverUrl,
                    contentDescription = track?.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(220.dp).clip(RoundedCornerShape(24.dp)),
                )
            }
            Text(track?.title ?: "", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(track?.artist ?: "", color = Color(0xFF9E9EA8), fontSize = 16.sp, textAlign = TextAlign.Center)
            if (!activeLine.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = activeLine,
                    color = Color(0xCCFFFFFF),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                )
            }
        }

        Text(
            text = "Click anywhere to return",
            color = Color(0x3DFFFFFF),
            fontSize = 12.sp,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

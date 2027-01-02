package com.softify.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.softify.data.importer.ImportedSpotifyCollection
import kotlinx.coroutines.launch

private val ImportSurface = Color(0xFF141418)
private val ImportCard = Color(0xFF1E1E24)
private val ImportAccentSpotify = Color(0xFF1DB954)
private val ImportTextPrimary = Color(0xFFF5F5F7)
private val ImportTextSecondary = Color(0xFF9A9AA3)
private val ImportError = Color(0xFFFB7185)

private enum class ImportStep { SELECT_PROVIDER, PASTE_LINK }

/**
 * Matches the Mochy Library Import flow (`Select provider` -> `Paste a link` -> `Read playlist`).
 * Uses keyless Spotify embed + Pathfinder GraphQL pagination (no API key, no rate limits).
 */
@Composable
fun SpotifyImportSheet(
    onReadSpotifyLink: suspend (url: String, onProgress: (Int, Int?) -> Unit) -> ImportedSpotifyCollection,
    onCommitImport: (ImportedSpotifyCollection) -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var step by remember { mutableStateOf(ImportStep.SELECT_PROVIDER) }
    var linkInput by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var loadedCount by remember { mutableStateOf(0) }
    var totalCount by remember { mutableStateOf<Int?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var preview by remember { mutableStateOf<ImportedSpotifyCollection?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xB8000000))
                .clickable(onClick = onDismiss)
                .padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(ImportSurface)
                    .clickable(onClick = {})
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (step == ImportStep.PASTE_LINK) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(ImportCard)
                                    .clickable {
                                        step = ImportStep.SELECT_PROVIDER
                                        errorText = null
                                        preview = null
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", tint = ImportTextPrimary, modifier = Modifier.size(18.dp))
                            }
                        }
                        Text(
                            text = if (step == ImportStep.SELECT_PROVIDER) "Select provider" else "Paste a link",
                            color = ImportTextPrimary,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(ImportCard)
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = ImportTextSecondary, modifier = Modifier.size(18.dp))
                    }
                }

                if (step == ImportStep.SELECT_PROVIDER) {
                    Text(
                        text = "Keyless & limit-free playlist importing. Paste any public Spotify playlist, album, or track link.",
                        color = ImportTextSecondary,
                        fontSize = 13.sp,
                    )
                    ProviderRow(
                        title = "Spotify",
                        subtitle = "Keyless · 10,000+ tracks · No rate limit",
                        dotColor = ImportAccentSpotify,
                        onClick = { step = ImportStep.PASTE_LINK },
                    )
                    ProviderRow(
                        title = "Import from a playlist link",
                        subtitle = "open.spotify.com/playlist/... · album · track · spotify.link",
                        dotColor = Color(0xFFE4E4E7),
                        isLinkIcon = true,
                        onClick = { step = ImportStep.PASTE_LINK },
                    )
                } else {
                    OutlinedTextField(
                        value = linkInput,
                        onValueChange = {
                            linkInput = it
                            errorText = null
                            preview = null
                        },
                        label = { Text("Playlist or album link", fontSize = 12.sp) },
                        placeholder = { Text("https://open.spotify.com/playlist/...", fontSize = 12.sp) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = ImportTextPrimary,
                            unfocusedTextColor = ImportTextPrimary,
                            focusedBorderColor = ImportAccentSpotify,
                            unfocusedBorderColor = Color(0xFF2D2D36),
                            focusedLabelColor = ImportAccentSpotify,
                            unfocusedLabelColor = ImportTextSecondary,
                            cursorColor = ImportTextPrimary,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(50))
                                .background(ImportCard)
                                .clickable {
                                    val pasted = clipboard.getText()?.text.orEmpty().trim()
                                    if (pasted.isNotEmpty()) {
                                        linkInput = pasted
                                        errorText = null
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Rounded.ContentPaste, null, tint = ImportTextPrimary, modifier = Modifier.size(16.dp))
                                Text("Paste", color = ImportTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .weight(1.4f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(50))
                                .background(if (isLoading) ImportCard else ImportAccentSpotify)
                                .clickable(enabled = !isLoading && linkInput.isNotBlank()) {
                                    scope.launch {
                                        isLoading = true
                                        errorText = null
                                        preview = null
                                        loadedCount = 0
                                        totalCount = null
                                        runCatching {
                                            onReadSpotifyLink(linkInput.trim()) { loaded, total ->
                                                loadedCount = loaded
                                                totalCount = total
                                            }
                                        }.onSuccess { result ->
                                            preview = result
                                        }.onFailure { err ->
                                            errorText = err.message ?: "Failed to read Spotify link."
                                        }
                                        isLoading = false
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isLoading) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    CircularProgressIndicator(
                                        color = ImportAccentSpotify,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    val total = totalCount
                                    val label = if (total != null && total > 0) {
                                        "$loadedCount / $total"
                                    } else if (loadedCount > 0) {
                                        "$loadedCount tracks…"
                                    } else {
                                        "Reading…"
                                    }
                                    Text(label, color = ImportTextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Text("Read playlist", color = Color(0xFF000000), fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }

                    errorText?.let { msg ->
                        Text(text = msg, color = ImportError, fontSize = 12.sp)
                    }

                    preview?.let { col ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(ImportCard)
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF282832)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (!col.coverUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = col.coverUrl,
                                        contentDescription = col.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Icon(Icons.Rounded.MusicNote, null, tint = ImportTextSecondary)
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = col.name,
                                    color = ImportTextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${col.tracks.size} tracks ready to play",
                                    color = ImportAccentSpotify,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                col.notice?.let { n ->
                                    Text(text = n, color = ImportTextSecondary, fontSize = 11.sp, maxLines = 2)
                                }
                            }
                        }

                        if (col.tracks.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color(0xFFFFFFFF))
                                    .clickable {
                                        onCommitImport(col)
                                        onDismiss()
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "Import ${col.tracks.size} tracks to Library",
                                    color = Color(0xFF000000),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                }
            }
        }
    }
}

@Composable
private fun ProviderRow(
    title: String,
    subtitle: String,
    dotColor: Color,
    isLinkIcon: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(ImportCard)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (isLinkIcon) Color(0xFF2B2B35) else dotColor.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center,
        ) {
            if (isLinkIcon) {
                Icon(Icons.Rounded.Link, null, tint = ImportTextPrimary, modifier = Modifier.size(18.dp))
            } else {
                Box(Modifier.size(14.dp).clip(CircleShape).background(dotColor))
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = ImportTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = ImportTextSecondary, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = ImportTextSecondary, modifier = Modifier.size(20.dp))
    }
}

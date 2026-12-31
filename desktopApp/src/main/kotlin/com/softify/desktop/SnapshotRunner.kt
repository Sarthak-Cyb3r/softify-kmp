package com.softify.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import com.softify.core.design.SoftifyTheme
import com.softify.core.model.AudioLabConfig
import com.softify.core.model.EightDPreset
import com.softify.core.model.LyricLine
import com.softify.core.model.Playlist
import com.softify.core.model.ReverbPreset
import com.softify.core.model.StreamInfo
import com.softify.core.model.SyncedLyrics
import com.softify.core.model.Track
import com.softify.core.native.EngineTelemetry
import com.softify.feature.audiolab.AudioLabScreen
import com.softify.feature.home.HomeScreen
import com.softify.feature.library.LibraryScreen
import com.softify.feature.player.FullScreenPlayerScreen
import com.softify.feature.search.SearchScreen
import com.softify.feature.settings.SettingsScreen
import com.softify.feature.shell.AppDestination
import com.softify.feature.shell.DesktopPlayerBar
import com.softify.feature.shell.DesktopSidebar
import com.softify.playback.PlaybackUiState
import org.jetbrains.skia.EncodedImageFormat
import java.awt.Color as AwtColor
import java.awt.GradientPaint
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/**
 * Headless Skia screenshot harness (desktop-only, excluded from Android).
 * Renders real 1280x800 PNGs of every Softify screen so visual defects are caught
 * from real pixels instead of blind code inspection.
 */
fun main(args: Array<String>) {
    val outDir = File(args.firstOrNull() ?: "ui-shots").apply { mkdirs() }
    val artDir = File(outDir, "_art").apply { mkdirs() }

    val c1 = makeCover(artDir, "pehli.png", AwtColor(0xD9, 0x5B, 0x43), AwtColor(0x3B, 0x1D, 0x2A), "PD")
    val c2 = makeCover(artDir, "kesariya.png", AwtColor(0xF0, 0x8A, 0x3C), AwtColor(0x4A, 0x1A, 0x12), "KS")
    val c3 = makeCover(artDir, "khuda.png", AwtColor(0x28, 0x7A, 0x8C), AwtColor(0x10, 0x25, 0x36), "KJ")
    val c4 = makeCover(artDir, "shape.png", AwtColor(0x7A, 0x62, 0xA8), AwtColor(0x1D, 0x18, 0x32), "SM")
    val c5 = makeCover(artDir, "rang.png", AwtColor(0xC9, 0x42, 0x62), AwtColor(0x2B, 0x10, 0x1D), "RJ")
    val c6 = makeCover(artDir, "blinding.png", AwtColor(0xD1, 0x2B, 0x2B), AwtColor(0x14, 0x0B, 0x16), "BL")

    val tracks = listOf(
        Track("ytm_1", "ytm_1", "Pehli Dafa", "Atif Aslam", "Pehli Dafa", 299_000, c1, isLiked = true),
        Track("ytm_2", "ytm_2", "Kesariya (From \"Brahmastra\")", "Arijit Singh", "Brahmastra", 268_000, c2),
        Track("ytm_3", "ytm_3", "Khuda Jaane", "Vishal & Sheykhar, KK, Shilpa Rao", "Bachna Ae Haseeno", 334_000, c3),
        Track("ytm_4", "ytm_4", "Shape Of My Heart", "Sting", "Ten Summoner's Tales", 280_000, c4),
        Track("ytm_5", "ytm_5", "Rang Jo Lagyo", "Atif Aslam & Shreya Ghoshal", "Ramaiya Vastavaiya", 297_000, c5),
        Track("ytm_6", "ytm_6", "Blinding Lights", "The Weeknd", "After Hours", 200_000, c6),
        Track("saavn_7", "saavn_7", "Dil Diyan Gallan", "Atif Aslam, Vishal-Shekhar", "Tiger Zinda Hai", 260_000, c2),
        Track("mono_8", "mono_8", "Tera Hone Laga Hoon", "Pritam, Atif Aslam", "Ajab Prem Ki Ghazab Kahani", 300_000, c3),
    )

    val lyrics = SyncedLyrics(
        trackId = "ytm_1",
        isSynced = true,
        providerName = "LRCLib",
        lines = listOf(
            LyricLine(0, "Dil kahe kahaaniyan pehli dafa"),
            LyricLine(12_000, "Armaano mein ravaaniyan pehli dafa"),
            LyricLine(24_000, "Ho gaya begana main hosh se pehli dafa"),
            LyricLine(36_000, "Pyaar ko pehchana ehsaas hai ye naya"),
            LyricLine(48_000, "Suniye, suniye, dil ki ye dhun suniye"),
            LyricLine(60_000, "Haan, aap ki baahon mein rehna hai ab mujhe"),
            LyricLine(72_000, "Khushboo aap ki saanson mein ghul gayi"),
        ),
    )

    val samplePlaylists = listOf(
        Playlist("p1", "Late Night Bollywood", c2, listOf("ytm_1", "ytm_2", "ytm_3")),
        Playlist("p2", "Workout Pump", c6, listOf("ytm_6", "ytm_4")),
        Playlist("p3", "Soft Classics", c4, listOf("ytm_4", "ytm_5")),
    )

    val labCfg = AudioLabConfig(
        eqEnabled = true,
        eqBandsDb = listOf(2.5f, 3.0f, 1.5f, 0.0f, -0.5f, 0.5f, 1.5f, 2.0f, 3.0f, 2.5f),
        widening3dEnabled = true,
        spatialWidthPct = 80,
        eightDEnabled = true,
        eightDPreset = EightDPreset.BALANCED,
        reverbEnabled = true,
        reverbPreset = ReverbPreset.HALL,
        reverbMixPct = 56,
        reverbRoomPct = 88,
        reverbDampPct = 40,
        dolbyAtmosEnabled = true,
    )

    val state = PlaybackUiState(
        currentTrack = tracks[0],
        queue = tracks,
        currentIndex = 0,
        isPlaying = true,
        positionMs = 38_000L,
        durationMs = 299_000L,
        volume = 0.78f,
        activeStream = StreamInfo("https://example.invalid/a", "m4a", "aac", 320_000, "jiosaavn_studio"),
        lyrics = lyrics,
        audioLab = labCfg,
        outputDeviceName = "Rockerz 421",
        likedIds = setOf("ytm_1", "ytm_2", "ytm_6"),
    )

    fun shellWrap(
        dest: AppDestination,
        content: @Composable () -> Unit,
    ): @Composable () -> Unit = {
        SoftifyTheme(auroraGlass = false) {
            Column(Modifier.fillMaxSize().background(Color(0xFF000000))) {
                Row(Modifier.weight(1f)) {
                    DesktopSidebar(
                        selected = dest,
                        onSelect = {},
                        playlists = samplePlaylists,
                    )
                    Box(Modifier.weight(1f)) { content() }
                }
                DesktopPlayerBar(
                    state = state,
                    onOpenFullPlayer = {},
                    onTogglePlay = {},
                    onPrev = {},
                    onNext = {},
                    onSeek = {},
                    onVolume = {},
                    onToggleLike = {},
                    onToggleShuffle = {},
                    onCycleRepeat = {},
                )
            }
        }
    }

    renderShot(outDir, "01_home.png", shellWrap(AppDestination.HOME) {
        HomeScreen(
            recentTracks = tracks.take(5),
            selectedMood = "All",
            onSelectMood = {},
            onPlayTrack = {},
            recommendedTracks = tracks.drop(5) + tracks.take(3),
        )
    })

    renderShot(outDir, "02_search_idle.png", shellWrap(AppDestination.SEARCH) {
        SearchScreen(
            results = emptyList(),
            isSearching = false,
            onSearch = {},
            onPlayTrack = {},
            onAddToQueue = {},
            recentQueries = listOf("Atif Aslam", "Kesariya", "Jeena Jeena", "Blinding Lights"),
            artworkUrls = listOf(c1, c2, c3, c4, c5, c6),
        )
    })

    renderShot(outDir, "03_search_results.png", shellWrap(AppDestination.SEARCH) {
        SearchScreen(
            results = tracks,
            isSearching = false,
            onSearch = {},
            onPlayTrack = {},
            onAddToQueue = {},
            onAddToPlaylist = {},
        )
    })

    renderShot(outDir, "04_library.png", shellWrap(AppDestination.LIBRARY) {
        LibraryScreen(
            likes = tracks.take(3),
            history = tracks.take(6),
            queue = tracks,
            onPlayTrack = {},
            playlists = samplePlaylists,
        )
    })

    renderShot(outDir, "05_audiolab_hub.png", shellWrap(AppDestination.AUDIO_LAB) {
        AudioLabScreen(
            config = labCfg,
            monochromeServers = listOf("https://tidal-api.example"),
            onConfigChange = {},
            onAddServer = {},
            onRemoveServer = {},
            telemetry = EngineTelemetry(bpm = 118f, vocalPct = 64, beat = 0.72f, bitPerfect = false),
        )
    })

    renderShot(outDir, "06_settings.png", shellWrap(AppDestination.SETTINGS) {
        SettingsScreen(
            auroraGlass = false,
            rustEngineActive = true,
            onToggleAuroraGlass = {},
            onOpenAudioLab = {},
        )
    })

    renderShot(outDir, "07_player_lyrics.png") {
        SoftifyTheme(auroraGlass = false) {
            FullScreenPlayerScreen(
                state = state,
                onClose = {},
                onOpenAudioLab = {},
                onTogglePlay = {},
                onPrev = {},
                onNext = {},
                onSeek = {},
                onVolume = {},
                onToggleLike = {},
            )
        }
    }

    // Also capture Audio Lab EQ, Audio FX, and Player Queue via simulated real click events!
    renderShotWithClick(outDir, "08_audiolab_eq.png", clickAt = Offset(480f, 260f), content = shellWrap(AppDestination.AUDIO_LAB) {
        AudioLabScreen(
            config = labCfg,
            monochromeServers = listOf("https://tidal-api.example"),
            onConfigChange = {},
            onAddServer = {},
            onRemoveServer = {},
            telemetry = EngineTelemetry(bpm = 118f, vocalPct = 64, beat = 0.72f, bitPerfect = false),
        )
    })

    renderShotWithClick(outDir, "09_audiolab_fx.png", clickAt = Offset(940f, 260f), content = shellWrap(AppDestination.AUDIO_LAB) {
        AudioLabScreen(
            config = labCfg,
            monochromeServers = listOf("https://tidal-api.example"),
            onConfigChange = {},
            onAddServer = {},
            onRemoveServer = {},
            telemetry = EngineTelemetry(bpm = 118f, vocalPct = 64, beat = 0.72f, bitPerfect = false),
        )
    })

    renderShotWithClickAndScroll(outDir, "11_audiolab_fx_reverb.png", clickAt = Offset(940f, 260f), scrollDeltaY = 8f, content = shellWrap(AppDestination.AUDIO_LAB) {
        AudioLabScreen(
            config = labCfg,
            monochromeServers = listOf("https://tidal-api.example"),
            onConfigChange = {},
            onAddServer = {},
            onRemoveServer = {},
            telemetry = EngineTelemetry(bpm = 118f, vocalPct = 64, beat = 0.72f, bitPerfect = false),
        )
    })

    renderShotWithClick(outDir, "10_player_queue.png", clickAt = Offset(680f, 42f)) {
        SoftifyTheme(auroraGlass = false) {
            FullScreenPlayerScreen(
                state = state,
                onClose = {},
                onOpenAudioLab = {},
                onTogglePlay = {},
                onPrev = {},
                onNext = {},
                onSeek = {},
                onVolume = {},
                onToggleLike = {},
            )
        }
    }

    artDir.deleteRecursively()
    println("Rendered UI screenshots to ${outDir.absolutePath}")
}

private fun renderShot(outDir: File, fileName: String, content: @Composable () -> Unit) {
    val scene = ImageComposeScene(width = 1280, height = 800, density = Density(1f), content = content)
    try {
        scene.render(0L)
        Thread.sleep(250L)
        var img = scene.render(16_000_000L)
        repeat(18) { idx ->
            Thread.sleep(16L)
            img = scene.render((idx + 2) * 16_000_000L)
        }
        val encoded = img.encodeToData(EncodedImageFormat.PNG) ?: error("Failed to encode $fileName")
        File(outDir, fileName).writeBytes(encoded.bytes)
    } finally {
        scene.close()
    }
}

private fun renderShotWithClick(
    outDir: File,
    fileName: String,
    clickAt: Offset,
    content: @Composable () -> Unit,
) {
    val scene = ImageComposeScene(width = 1280, height = 800, density = Density(1f), content = content)
    try {
        scene.render(0L)
        Thread.sleep(220L)
        scene.render(16_000_000L)
        scene.sendPointerEvent(PointerEventType.Press, clickAt, button = PointerButton.Primary)
        scene.render(32_000_000L)
        scene.sendPointerEvent(PointerEventType.Release, clickAt, button = PointerButton.Primary)
        var img = scene.render(48_000_000L)
        repeat(28) { idx ->
            Thread.sleep(16L)
            img = scene.render((idx + 4) * 16_000_000L)
        }
        val encoded = img.encodeToData(EncodedImageFormat.PNG) ?: error("Failed to encode $fileName")
        File(outDir, fileName).writeBytes(encoded.bytes)
    } finally {
        scene.close()
    }
}

private fun renderShotWithClickAndScroll(
    outDir: File,
    fileName: String,
    clickAt: Offset,
    scrollDeltaY: Float,
    content: @Composable () -> Unit,
) {
    val scene = ImageComposeScene(width = 1280, height = 800, density = Density(1f), content = content)
    try {
        scene.render(0L)
        Thread.sleep(200L)
        scene.render(16_000_000L)
        scene.sendPointerEvent(PointerEventType.Press, clickAt, button = PointerButton.Primary)
        scene.render(32_000_000L)
        scene.sendPointerEvent(PointerEventType.Release, clickAt, button = PointerButton.Primary)
        repeat(16) { idx ->
            Thread.sleep(16L)
            scene.render((idx + 4) * 16_000_000L)
        }
        repeat(10) { idx ->
            scene.sendPointerEvent(
                PointerEventType.Scroll,
                Offset(760f, 460f),
                scrollDelta = Offset(0f, scrollDeltaY),
            )
            scene.render((idx + 22) * 16_000_000L)
        }
        var img = scene.render(600_000_000L)
        repeat(8) { idx ->
            Thread.sleep(16L)
            img = scene.render((idx + 40) * 16_000_000L)
        }
        val encoded = img.encodeToData(EncodedImageFormat.PNG) ?: error("Failed to encode $fileName")
        File(outDir, fileName).writeBytes(encoded.bytes)
    } finally {
        scene.close()
    }
}

private fun makeCover(dir: File, name: String, top: AwtColor, bottom: AwtColor, initials: String): String {
    val f = File(dir, name)
    val bi = BufferedImage(400, 400, BufferedImage.TYPE_INT_ARGB)
    val g = bi.createGraphics()
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
    g.paint = GradientPaint(0f, 0f, top, 400f, 400f, bottom)
    g.fillRect(0, 0, 400, 400)
    // Soft decorative accent disc
    g.color = AwtColor(255, 255, 255, 36)
    g.fillOval(210, -40, 260, 260)
    g.color = AwtColor(255, 255, 255, 210)
    g.font = java.awt.Font("SansSerif", java.awt.Font.BOLD, 110)
    val fm = g.fontMetrics
    g.drawString(initials, (400 - fm.stringWidth(initials)) / 2, 235)
    g.dispose()
    ImageIO.write(bi, "png", f)
    return f.toURI().toString()
}

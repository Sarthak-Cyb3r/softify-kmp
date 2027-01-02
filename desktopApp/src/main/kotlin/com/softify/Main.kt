package com.softify

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.softify.core.database.PlaylistDao
import com.softify.core.database.SoftifyDatabase
import com.softify.core.design.SoftifyTheme
import com.softify.core.model.Playlist
import com.softify.core.model.Track
import com.softify.core.native.RustAudioEngine
import com.softify.core.network.HttpClientFactory
import com.softify.core.network.SoftifyImageLoader
import com.softify.data.artwork.SpotifyArtworkResolver
import com.softify.data.autoeq.AutoEqService
import com.softify.data.importer.KeylessSpotifyImporter
import com.softify.data.lyrics.CompositeLyricsProvider
import com.softify.data.lyrics.GeniusProvider
import com.softify.data.lyrics.KugouProvider
import com.softify.data.lyrics.LrcLibProvider
import com.softify.data.lyrics.LyricsPlusProvider
import com.softify.data.lyrics.NetEaseProvider
import com.softify.data.lyrics.SaavnLyricsProvider
import com.softify.data.lyrics.SimpMusicProvider
import com.softify.data.lyrics.UnisonProvider
import com.softify.data.recommend.RecommendationEngine
import com.softify.data.recommend.SessionFeedbackTracker
import com.softify.data.recommend.YtMusicRadioProvider
import com.softify.data.resolvers.HybridStreamResolver
import com.softify.data.resolvers.MonochromeResolver
import com.softify.data.resolvers.MonochromeServerProbe
import com.softify.data.resolvers.SaavnResolver
import com.softify.data.resolvers.YtMusicResolver
import com.softify.data.search.CompositeSearchEngine
import com.softify.data.search.MonochromeSearchProvider
import com.softify.data.search.SaavnSearchProvider
import com.softify.data.search.SearchHistoryStore
import com.softify.data.search.YtMusicMoodsProvider
import com.softify.data.search.YtMusicSearchProvider
import com.softify.data.search.YtmMoodSection
import com.softify.data.updater.GitHubReleaseUpdater
import com.softify.desktop.KeyboardShortcutsDialog
import com.softify.desktop.MprisCallbacks
import com.softify.desktop.MprisController
import com.softify.desktop.PipeWireDeviceProbe
import com.softify.feature.album.AlbumDetailScreen
import com.softify.feature.artist.ArtistDetailScreen
import com.softify.feature.audiolab.AudioLabScreen
import com.softify.feature.extras.CarModeScreen
import com.softify.feature.extras.ScreensaverScreen
import com.softify.feature.extras.WrappedDialog
import com.softify.feature.home.HomeScreen
import com.softify.feature.library.LibraryScreen
import com.softify.feature.library.SpotifyImportSheet
import com.softify.feature.player.FullScreenPlayerScreen
import com.softify.feature.player.LyricsOffsetDialog
import com.softify.feature.player.LyricsProviderDialog
import com.softify.feature.player.SleepTimerDialog
import com.softify.feature.player.TrackContextMenuSheet
import com.softify.feature.playlist.AddToPlaylistDialog
import com.softify.feature.playlist.PlaylistDetailScreen
import com.softify.feature.search.SearchScreen
import com.softify.feature.settings.SettingsScreen
import com.softify.feature.shell.AppDestination
import com.softify.feature.shell.DesktopPlayerBar
import com.softify.feature.shell.DesktopSidebar
import com.softify.playback.AutoplayCoordinator
import com.softify.playback.AutoplayRecovery
import com.softify.playback.SleepTimerController
import com.softify.playback.SoftifyPlaybackController
import kotlinx.coroutines.launch

fun main() = application {
    val db = remember { SoftifyDatabase() }
    val playlistDao = remember { PlaylistDao() }
    val http = remember { HttpClientFactory.create() }
    remember(http) { SoftifyImageLoader.install(http); true }
    val engine = remember { RustAudioEngine() }
    val autoEq = remember { AutoEqService(http) }
    val updater = remember { GitHubReleaseUpdater(http) }
    val spotifyArtwork = remember {
        SpotifyArtworkResolver(
            http = http,
            cacheGet = db::getSpotifyArtwork,
            cachePut = db::saveSpotifyArtwork,
            spotifyOnlyProvider = { true },
        )
    }
    val spotifyImporter = remember { KeylessSpotifyImporter(http) }
    val ytMoods = remember { YtMusicMoodsProvider(http) }
    val mpris = remember { MprisController() }
    val scoreMatch: (Track, String, String, Long, String) -> Float = { target, title, artists, durMs, album ->
        engine.matchTrackScore(
            target.title, target.artist, target.durationMs, target.album.orEmpty(),
            title, artists, durMs, album,
        )
    }
    val ytMusic = remember { YtMusicResolver(http) }
    val saavn = remember { SaavnResolver(http, scoreMatch) }
    val monochrome = remember { MonochromeResolver(http) { db.listMonochromeServers() } }
    val resolver = remember { HybridStreamResolver(monochrome, saavn, ytMusic) }
    val ytSearch = remember { YtMusicSearchProvider(http) }
    val saavnSearch = remember { SaavnSearchProvider(http) }
    val monoSearch = remember { MonochromeSearchProvider(http) { db.listMonochromeServers() } }
    val ytRadio = remember { YtMusicRadioProvider(http) }
    val searchEngine = remember {
        CompositeSearchEngine(
            ytSearch = ytSearch::searchTracks,
            saavnSearch = saavnSearch::searchTracks,
            monochromeSearch = monoSearch::searchTracks,
            ytSuggest = ytSearch::suggest,
            scoreMatch = scoreMatch,
        )
    }
    val feedback = remember { SessionFeedbackTracker() }
    val recommendationEngine = remember {
        RecommendationEngine(
            fetchYtRadio = ytRadio::fetchUpNext,
            fetchSaavnRadio = saavnSearch::recommendations,
            searchCatalog = ytSearch::searchTracks,
            feedback = feedback,
        )
    }
    val lrcLib = remember { LrcLibProvider(http) }
    val simpMusic = remember { SimpMusicProvider(http, lrcLib) }
    val unison = remember { UnisonProvider(http, lrcLib) }
    val lyricsPlus = remember { LyricsPlusProvider(http) }
    val netEase = remember { NetEaseProvider(http, lrcLib, scoreMatch) }
    val kugou = remember { KugouProvider(http, lrcLib) }
    val saavnLyrics = remember { SaavnLyricsProvider(http, scoreMatch) }
    val genius = remember { GeniusProvider(http, scoreMatch) }
    val lyricsProvider = remember {
        CompositeLyricsProvider(
            syncedProviders = listOf(
                lrcLib::fetch,
                simpMusic::fetch,
                unison::fetch,
                lyricsPlus::fetch,
                netEase::fetch,
                kugou::fetch,
            ),
            fallbackProviders = listOf(
                saavnLyrics::fetch,
                genius::fetch,
            ),
            namedProviders = mapOf(
                "LRCLib" to lrcLib::fetch,
                "SimpMusic" to simpMusic::fetch,
                "Unison" to unison::fetch,
                "LyricsPlus" to lyricsPlus::fetch,
                "NetEase" to netEase::fetch,
                "KuGou" to kugou::fetch,
                "JioSaavn" to saavnLyrics::fetch,
                "Genius" to genius::fetch,
            ),
        )
    }
    val autoplay = remember {
        AutoplayCoordinator(
            fetchRelated = { seed ->
                recommendationEngine.generateUpNext(
                    seed = seed,
                    history = db.listHistory(30),
                    likes = db.listLikes(),
                    desiredCount = 15,
                )
            },
            fetchArtistFallback = { seed ->
                val primary = AutoplayRecovery.extractIndividualArtists(seed.artist).firstOrNull() ?: seed.artist
                searchEngine.search("$primary songs", limit = 15).results
            },
        )
    }
    val autoplayRecovery = remember {
        AutoplayRecovery(
            fetchPrimary = autoplay::fetchNextTracks,
            searchByQuery = { q, limit -> searchEngine.search(q, limit = limit).results },
        )
    }
    var sleepTimerRef by remember { mutableStateOf<SleepTimerController?>(null) }
    val controller = remember {
        SoftifyPlaybackController(
            engine = engine,
            resolver = resolver,
            lyricsProvider = lyricsProvider,
            autoplay = autoplay,
            db = db,
            spotifyArtwork = spotifyArtwork,
            autoplayRecovery = autoplayRecovery,
            onTrackSkipped = feedback::recordSkip,
            onTrackCompleted = feedback::recordCompletion,
            onTrackEndedCheck = { sleepTimerRef?.onTrackEnded() == true },
        )
    }
    val sleepTimer = remember(controller) {
        SleepTimerController(onExpire = controller::pauseForSleepTimer).also { sleepTimerRef = it }
    }
    var showShortcuts by remember { mutableStateOf(false) }

    Window(
        onCloseRequest = {
            mpris.close()
            sleepTimer.close()
            controller.close()
            playlistDao.close()
            http.close()
            exitApplication()
        },
        title = "Softify",
        state = rememberWindowState(width = 1280.dp, height = 800.dp),
        onKeyEvent = { ev ->
            if (ev.type == KeyEventType.KeyDown) {
                when (ev.key) {
                    Key.F1 -> {
                        showShortcuts = true
                        true
                    }
                    Key.Spacebar -> {
                        controller.togglePlayPause()
                        true
                    }
                    Key.DirectionRight -> {
                        controller.skipNext()
                        true
                    }
                    Key.DirectionLeft -> {
                        controller.skipPrevious()
                        true
                    }
                    else -> false
                }
            } else {
                false
            }
        },
    ) {
        val state by controller.state.collectAsState()
        val scope = rememberCoroutineScope()
        var dest by remember { mutableStateOf(AppDestination.HOME) }
        var showFullPlayer by remember { mutableStateOf(false) }
        var auroraGlass by remember { mutableStateOf(db.getSetting("aurora_glass") == "true") }
        var romanizeLyrics by remember { mutableStateOf(db.getSetting("romanize_lyrics") == "true") }
        var lyricsOffsetMs by remember { mutableStateOf(db.getSetting("lyrics_offset_ms")?.toLongOrNull() ?: 0L) }
        var showSpotifyImport by remember { mutableStateOf(false) }
        var showLyricsProvider by remember { mutableStateOf(false) }
        var showLyricsOffset by remember { mutableStateOf(false) }
        var showSleepTimer by remember { mutableStateOf(false) }
        var ytmMoodSections by remember { mutableStateOf<List<YtmMoodSection>>(emptyList()) }
        val spotifyOnlyArtwork = true
        var selectedMood by remember { mutableStateOf("All") }
        var searchResults by remember { mutableStateOf<List<Track>>(emptyList()) }
        var searchToken by remember { mutableStateOf(0) }
        var searchJob by remember { mutableStateOf<Job?>(null) }
        var suggestJob by remember { mutableStateOf<Job?>(null) }
        var detailJob by remember { mutableStateOf<Job?>(null) }
        var searchSuggestions by remember { mutableStateOf<List<String>>(emptyList()) }
        var recentQueries by remember {
            mutableStateOf(SearchHistoryStore.decode(db.getSetting(SearchHistoryStore.SETTINGS_KEY)))
        }
        var isSearching by remember { mutableStateOf(false) }
        var homeRecommendations by remember { mutableStateOf<List<Track>>(emptyList()) }
        var isLoadingRecs by remember { mutableStateOf(false) }
        var monochromeServers by remember { mutableStateOf(db.listMonochromeServers()) }
        var likes by remember { mutableStateOf(db.listLikes()) }
        var history by remember { mutableStateOf(db.listHistory()) }
        var playlists by remember { mutableStateOf(playlistDao.listPlaylists()) }
        var openPlaylist by remember { mutableStateOf<Playlist?>(null) }
        var openPlaylistTracks by remember { mutableStateOf<List<Track>>(emptyList()) }
        var playlistReloadToken by remember { mutableStateOf(0) }
        var openArtist by remember { mutableStateOf<String?>(null) }
        var artistTracks by remember { mutableStateOf<List<Track>>(emptyList()) }
        var openAlbum by remember { mutableStateOf<Pair<String, String>?>(null) }
        var albumTracks by remember { mutableStateOf<List<Track>>(emptyList()) }
        var telemetry by remember { mutableStateOf<com.softify.core.native.EngineTelemetry?>(null) }
        var showCarMode by remember { mutableStateOf(false) }
        var showScreensaver by remember { mutableStateOf(false) }
        var showWrapped by remember { mutableStateOf(false) }
        var playlistPickerTrack by remember { mutableStateOf<Track?>(null) }
        var menuTrack by remember { mutableStateOf<Track?>(null) }

        LaunchedEffect(Unit) {
            mpris.startCommandLoop(
                MprisCallbacks(
                    onPlay = { if (!controller.state.value.isPlaying) controller.togglePlayPause() },
                    onPause = { if (controller.state.value.isPlaying) controller.togglePlayPause() },
                    onPlayPause = controller::togglePlayPause,
                    onNext = controller::skipNext,
                    onPrevious = controller::skipPrevious,
                    onStop = { if (controller.state.value.isPlaying) controller.togglePlayPause() },
                    onSeekOffsetMs = { offset -> controller.seekTo((controller.state.value.positionMs + offset).coerceAtLeast(0L)) },
                    onSetPositionMs = { pos -> controller.seekTo(pos.coerceAtLeast(0L)) },
                    onRaise = { java.awt.EventQueue.invokeLater { window.toFront() } },
                    onQuit = {
                        mpris.close()
                        sleepTimer.close()
                        controller.close()
                        playlistDao.close()
                        http.close()
                        exitApplication()
                    },
                ),
            )
            controller.setOutputDeviceName(PipeWireDeviceProbe.activeSinkName())
            ytmMoodSections = ytMoods.fetchMoodsAndGenres("IN")
        }
        LaunchedEffect(state.currentTrack, state.isPlaying, state.positionMs / 1000L, state.durationMs) {
            mpris.publishNowPlaying(
                track = state.currentTrack,
                isPlaying = state.isPlaying,
                positionMs = state.positionMs,
                durationMs = state.durationMs,
            )
        }
        LaunchedEffect(state.currentTrack, state.likedIds, spotifyOnlyArtwork) {
            val rawLikes = db.listLikes()
            val rawHistory = db.listHistory()
            likes = rawLikes.map(spotifyArtwork::applyCached)
            history = rawHistory.map(spotifyArtwork::applyCached)
            if (rawHistory.any { !SpotifyArtworkResolver.isSpotifyCoverUrl(spotifyArtwork.applyCached(it).coverUrl) }) {
                spotifyArtwork.enrichTracksProgressive(rawHistory, maxLookups = 16) { updated ->
                    history = updated
                }
            }
            if (rawLikes.any { !SpotifyArtworkResolver.isSpotifyCoverUrl(spotifyArtwork.applyCached(it).coverUrl) }) {
                spotifyArtwork.enrichTracksProgressive(rawLikes, maxLookups = 12) { updated ->
                    likes = updated
                }
            }
        }
        LaunchedEffect(selectedMood, history.firstOrNull()?.id, likes.size, spotifyOnlyArtwork) {
            isLoadingRecs = true
            val rawFeed = recommendationEngine.generateHomeFeed(
                mood = selectedMood,
                history = history,
                likes = likes,
                desiredCount = 18,
            )
            // Show cached Spotify covers immediately, then stream each resolved cover in live.
            homeRecommendations = rawFeed.map(spotifyArtwork::applyCached)
            isLoadingRecs = false
            spotifyArtwork.enrichTracksProgressive(rawFeed, maxLookups = 18) { updated ->
                homeRecommendations = updated
            }
        }
        LaunchedEffect(dest, state.positionMs / 2000L) {
            if (dest == AppDestination.AUDIO_LAB) {
                telemetry = withContext(Dispatchers.IO) { engine.readTelemetry() }
            }
        }
        LaunchedEffect(openPlaylist?.id, playlistReloadToken) {
            val pid = openPlaylist?.id
            openPlaylistTracks = if (pid == null) {
                emptyList()
            } else {
                withContext(Dispatchers.IO) { playlistDao.listTracks(pid) }
            }
        }
        LaunchedEffect(searchToken) {
            val snapshot = searchResults
            if (snapshot.isNotEmpty() &&
                snapshot.any { !SpotifyArtworkResolver.isSpotifyCoverUrl(it.coverUrl) }
            ) {
                spotifyArtwork.enrichTracksProgressive(snapshot, maxLookups = 18) { updated ->
                    searchResults = updated
                }
            }
        }

        SoftifyTheme(auroraGlass = auroraGlass) {
            if (showShortcuts) {
                KeyboardShortcutsDialog(onDismiss = { showShortcuts = false })
            }
            if (showSpotifyImport) {
                SpotifyImportSheet(
                    onReadSpotifyLink = { url, onProgress ->
                        spotifyImporter.importFromUrl(url, onProgress)
                    },
                    onCommitImport = { imported ->
                        playlistDao.importPlaylist(imported.name, imported.coverUrl, imported.tracks)
                        playlists = playlistDao.listPlaylists()
                        dest = AppDestination.LIBRARY
                    },
                    onDismiss = { showSpotifyImport = false },
                )
            }
            if (showLyricsProvider) {
                LyricsProviderDialog(
                    activeProvider = state.lyrics?.providerName,
                    onSelect = { providerName ->
                        val t = state.currentTrack ?: return@LyricsProviderDialog
                        scope.launch {
                            lyricsProvider.getLyricsFromProvider(t, providerName)?.let(controller::replaceLyrics)
                        }
                    },
                    onDismiss = { showLyricsProvider = false },
                )
            }
            if (showLyricsOffset) {
                LyricsOffsetDialog(
                    offsetMs = lyricsOffsetMs,
                    onChange = { nextOff ->
                        lyricsOffsetMs = nextOff
                        db.setSetting("lyrics_offset_ms", nextOff.toString())
                    },
                    onDismiss = { showLyricsOffset = false },
                )
            }
            if (showSleepTimer) {
                SleepTimerDialog(
                    activeLabel = sleepTimer.formatLabel(),
                    onSelectMinutes = { mins -> sleepTimer.setMinutes(mins) },
                    onSelectEndOfTrack = { sleepTimer.setEndOfTrack(true) },
                    onCancel = { sleepTimer.cancel() },
                    onDismiss = { showSleepTimer = false },
                )
            }
            if (showWrapped) {
                WrappedDialog(
                    history = history,
                    likesCount = likes.size,
                    onDismiss = { showWrapped = false },
                )
            }
            playlistPickerTrack?.let { pickTrack ->
                AddToPlaylistDialog(
                    track = pickTrack,
                    playlists = playlists,
                    onAddToExisting = { pl, t ->
                        playlistDao.addTrack(pl.id, t)
                        playlists = playlistDao.listPlaylists()
                    },
                    onCreateAndAdd = { name, t ->
                        val created = playlistDao.createPlaylist(name)
                        playlistDao.addTrack(created.id, t)
                        playlists = playlistDao.listPlaylists()
                    },
                    onDismiss = { playlistPickerTrack = null },
                )
            }
            menuTrack?.let { target ->
                TrackContextMenuSheet(
                    track = target,
                    isLiked = target.id in state.likedIds,
                    onDismiss = { menuTrack = null },
                    onToggleLike = controller::toggleLike,
                    onPlayNext = controller::playNext,
                    onAddToQueue = controller::addToQueue,
                    onAddToPlaylist = {
                        menuTrack = null
                        playlistPickerTrack = it
                    },
                    onViewArtist = { artist ->
                        menuTrack = null
                        openArtist = artist
                        scope.launch { artistTracks = ytMusic.search(artist, limit = 20) }
                    },
                    onViewAlbum = { album, artist ->
                        menuTrack = null
                        openAlbum = album to artist
                        scope.launch { albumTracks = ytMusic.search("$album $artist", limit = 20) }
                    },
                    onOpenAudioLab = {
                        menuTrack = null
                        dest = AppDestination.AUDIO_LAB
                    },
                    onStartRadio = {
                        menuTrack = null
                        controller.startRadio(it)
                    },
                    onOpenSleepTimer = {
                        menuTrack = null
                        showSleepTimer = true
                    },
                    onToggleRomanize = {
                        romanizeLyrics = !romanizeLyrics
                        db.setSetting("romanize_lyrics", romanizeLyrics.toString())
                    },
                    romanizeEnabled = romanizeLyrics,
                    onOpenLyricsProvider = {
                        menuTrack = null
                        showLyricsProvider = true
                    },
                    onOpenLyricsOffset = {
                        menuTrack = null
                        showLyricsOffset = true
                    },
                    sleepTimerLabel = sleepTimer.formatLabel(),
                )
            }
            if (showCarMode) {
                CarModeScreen(
                    state = state,
                    onTogglePlay = controller::togglePlayPause,
                    onPrev = controller::skipPrevious,
                    onNext = controller::skipNext,
                    onClose = { showCarMode = false },
                )
            } else if (showScreensaver) {
                ScreensaverScreen(
                    state = state,
                    onDismiss = { showScreensaver = false },
                )
            } else if (showFullPlayer && state.currentTrack != null) {
                FullScreenPlayerScreen(
                    state = state,
                    onClose = { showFullPlayer = false },
                    onOpenAudioLab = {
                        showFullPlayer = false
                        dest = AppDestination.AUDIO_LAB
                    },
                    onTogglePlay = controller::togglePlayPause,
                    onPrev = controller::skipPrevious,
                    onNext = controller::skipNext,
                    onSeek = controller::seekTo,
                    onVolume = controller::setVolume,
                    onToggleLike = { state.currentTrack?.let(controller::toggleLike) },
                    onAddToPlaylist = { playlistPickerTrack = state.currentTrack },
                    onOpenCarMode = { showCarMode = true },
                    onOpenScreensaver = { showScreensaver = true },
                    onOpenArtist = { artist ->
                        showFullPlayer = false
                        openArtist = artist
                        detailJob?.cancel()
                        detailJob = scope.launch { artistTracks = ytMusic.search(artist, limit = 20) }
                    },
                    onOpenAlbum = { album, artist ->
                        showFullPlayer = false
                        openAlbum = album to artist
                        detailJob?.cancel()
                        detailJob = scope.launch { albumTracks = ytMusic.search("$album $artist", limit = 20) }
                    },
                    onQueueJumpTo = controller::jumpToQueueIndex,
                    onQueueReorder = controller::reorderQueue,
                    onQueueRemove = controller::removeFromQueue,
                    onQueueShuffleUpcoming = controller::shuffleUpcoming,
                    onQueueClearUpcoming = controller::clearUpcoming,
                    romanizeLyrics = romanizeLyrics,
                    lyricsOffsetMs = lyricsOffsetMs,
                    onOpenTrackMenu = { menuTrack = state.currentTrack },
                )
            } else {
                Column(Modifier.fillMaxSize()) {
                    Row(Modifier.weight(1f)) {
                        DesktopSidebar(
                            selected = dest,
                            onSelect = {
                                openPlaylist = null
                                openArtist = null
                                openAlbum = null
                                dest = it
                            },
                            playlists = playlists,
                            onOpenPlaylist = { pl ->
                                openArtist = null
                                openAlbum = null
                                openPlaylist = pl
                            },
                            onQuickCreatePlaylist = {
                                val created = playlistDao.createPlaylist("Playlist ${playlists.size + 1}")
                                playlists = playlistDao.listPlaylists()
                                openPlaylist = created
                            },
                            onShowShortcuts = { showShortcuts = true },
                        )
                        Box(Modifier.weight(1f)) {
                            val activePlaylist = openPlaylist
                            val activeArtist = openArtist
                            val activeAlbum = openAlbum
                            val navKey: String = when {
                                activePlaylist != null -> "pl_${activePlaylist.id}"
                                activeArtist != null -> "ar_$activeArtist"
                                activeAlbum != null -> "al_${activeAlbum.first}_${activeAlbum.second}"
                                else -> "dest_${dest.name}"
                            }
                            AnimatedContent(
                                targetState = navKey,
                                transitionSpec = {
                                    (fadeIn(tween(180)) + slideInVertically(tween(200)) { it / 40 }) togetherWith fadeOut(tween(120))
                                },
                                modifier = Modifier.fillMaxSize(),
                            ) { key ->
                            when {
                                key.startsWith("pl_") && activePlaylist != null -> PlaylistDetailScreen(
                                    playlist = activePlaylist,
                                    tracks = openPlaylistTracks,
                                    onBack = { openPlaylist = null },
                                    onPlayAll = controller::playQueue,
                                    onRemoveTrack = { trackId ->
                                        playlistDao.removeTrack(activePlaylist.id, trackId)
                                        playlists = playlistDao.listPlaylists()
                                        openPlaylist = playlists.find { it.id == activePlaylist.id }
                                        playlistReloadToken += 1
                                    },
                                )
                                key.startsWith("ar_") && activeArtist != null -> ArtistDetailScreen(
                                    artistName = activeArtist,
                                    tracks = artistTracks,
                                    onBack = { openArtist = null },
                                    onPlayAll = controller::playQueue,
                                )
                                key.startsWith("al_") && activeAlbum != null -> AlbumDetailScreen(
                                    albumTitle = activeAlbum.first,
                                    artistName = activeAlbum.second,
                                    tracks = albumTracks,
                                    onBack = { openAlbum = null },
                                    onPlayAll = controller::playQueue,
                                )
                                dest == AppDestination.HOME -> HomeScreen(
                                    recentTracks = history,
                                    selectedMood = selectedMood,
                                    onSelectMood = { mood ->
                                        selectedMood = if (selectedMood == mood) "All" else mood
                                    },
                                    onPlayTrack = controller::playSingle,
                                    onOpenAudioLab = { dest = AppDestination.AUDIO_LAB },
                                    onOpenWrapped = { showWrapped = true },
                                    onTrackMenu = { menuTrack = it },
                                    onOpenArtist = { artist ->
                                        openArtist = artist
                                        detailJob?.cancel()
                                        detailJob = scope.launch { artistTracks = searchEngine.search(artist, limit = 20).results }
                                    },
                                    recommendedTracks = homeRecommendations,
                                    isLoadingRecommendations = isLoadingRecs,
                                )
                                dest == AppDestination.SEARCH -> SearchScreen(
                                    results = searchResults,
                                    isSearching = isSearching,
                                    suggestions = searchSuggestions,
                                    recentQueries = recentQueries,
                                    onQueryChange = { q ->
                                        suggestJob?.cancel()
                                        if (q.length < 2) {
                                            searchSuggestions = emptyList()
                                        } else {
                                            suggestJob = scope.launch { searchSuggestions = searchEngine.suggest(q, limit = 6) }
                                        }
                                    },
                                    onClearHistory = {
                                        recentQueries = emptyList()
                                        db.setSetting(SearchHistoryStore.SETTINGS_KEY, SearchHistoryStore.encode(emptyList()))
                                    },
                                    onSearch = { q ->
                                        val updatedHistory = SearchHistoryStore.record(recentQueries, q)
                                        recentQueries = updatedHistory
                                        db.setSetting(SearchHistoryStore.SETTINGS_KEY, SearchHistoryStore.encode(updatedHistory))
                                        searchJob?.cancel()
                                        searchJob = scope.launch {
                                            isSearching = true
                                            searchResults = searchEngine.search(q, limit = 30).results
                                            searchToken += 1
                                            isSearching = false
                                        }
                                    },
                                    onPlayTrack = controller::playSingle,
                                    onAddToQueue = controller::addToQueue,
                                    onAddToPlaylist = { playlistPickerTrack = it },
                                    onTrackMenu = { menuTrack = it },
                                    artworkUrls = (history + likes + homeRecommendations)
                                        .mapNotNull { it.coverUrl?.takeIf(String::isNotBlank) }
                                        .distinct(),
                                    ytmMoodSections = ytmMoodSections,
                                    onFetchMoodShelves = { cat -> ytMoods.fetchCategoryShelves(cat, "IN") },
                                    onFetchMoodPlaylistTracks = { bid -> ytMoods.fetchPlaylistTracks(bid, "IN") },
                                    onPlayAllTracks = controller::playQueue,
                                )
                                dest == AppDestination.LIBRARY -> LibraryScreen(
                                    likes = likes,
                                    history = history,
                                    queue = state.queue,
                                    onPlayTrack = controller::playSingle,
                                    onPlayAll = controller::playQueue,
                                    playlists = playlists,
                                    onCreatePlaylist = { name ->
                                        playlistDao.createPlaylist(name)
                                        playlists = playlistDao.listPlaylists()
                                    },
                                    onOpenPlaylist = { openPlaylist = it },
                                    onDeletePlaylist = { pl ->
                                        playlistDao.deletePlaylist(pl.id)
                                        playlists = playlistDao.listPlaylists()
                                    },
                                    onOpenWrapped = { showWrapped = true },
                                    onOpenImport = { showSpotifyImport = true },
                                )
                                dest == AppDestination.AUDIO_LAB -> AudioLabScreen(
                                    config = state.audioLab,
                                    monochromeServers = monochromeServers,
                                    onConfigChange = controller::updateAudioLab,
                                    onAddServer = { url ->
                                        db.addMonochromeServer(url)
                                        monochromeServers = db.listMonochromeServers()
                                    },
                                    onRemoveServer = { url ->
                                        db.removeMonochromeServer(url)
                                        monochromeServers = db.listMonochromeServers()
                                    },
                                    autoEqService = autoEq,
                                    onAuditionOriginalChange = controller::setAuditionOriginal,
                                    telemetry = telemetry,
                                    onProbeServer = { url -> MonochromeServerProbe.probe(http, url) },
                                )
                                dest == AppDestination.SETTINGS -> SettingsScreen(
                                    auroraGlass = auroraGlass,
                                    rustEngineActive = engine.isAvailable,
                                    onToggleAuroraGlass = { enabled ->
                                        auroraGlass = enabled
                                        db.setSetting("aurora_glass", enabled.toString())
                                    },
                                    onOpenAudioLab = { dest = AppDestination.AUDIO_LAB },
                                    onCheckUpdates = updater::checkLatest,
                                    onOpenWrapped = { showWrapped = true },
                                    romanizeLyrics = romanizeLyrics,
                                    onToggleRomanizeLyrics = { enabled ->
                                        romanizeLyrics = enabled
                                        db.setSetting("romanize_lyrics", enabled.toString())
                                    },
                                )
                            }
                            }
                        }
                    }
                    DesktopPlayerBar(
                        state = state,
                        onOpenFullPlayer = { showFullPlayer = true },
                        onTogglePlay = controller::togglePlayPause,
                        onPrev = controller::skipPrevious,
                        onNext = controller::skipNext,
                        onSeek = controller::seekTo,
                        onVolume = controller::setVolume,
                        onToggleLike = { state.currentTrack?.let(controller::toggleLike) },
                        onToggleShuffle = controller::toggleShuffle,
                        onCycleRepeat = controller::cycleRepeatMode,
                        onOpenAudioLab = { dest = AppDestination.AUDIO_LAB },
                    )
                }
            }
        }
    }
}

package com.softify.android

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.softify.core.database.PlaylistDao
import com.softify.core.database.SoftifyDatabase
import com.softify.core.design.SoftifyTheme
import com.softify.core.model.Playlist
import com.softify.core.model.Track
import com.softify.core.native.RustAudioEngine
import com.softify.core.network.HttpClientFactory
import com.softify.data.autoeq.AutoEqService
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
import com.softify.data.search.YtMusicSearchProvider
import com.softify.data.updater.GitHubReleaseUpdater
import com.softify.feature.album.AlbumDetailScreen
import com.softify.feature.artist.ArtistDetailScreen
import com.softify.feature.audiolab.AudioLabScreen
import com.softify.feature.extras.CarModeScreen
import com.softify.feature.extras.ScreensaverScreen
import com.softify.feature.extras.WrappedDialog
import com.softify.feature.home.HomeScreen
import com.softify.feature.library.LibraryScreen
import com.softify.feature.player.FullScreenPlayerScreen
import com.softify.feature.player.TrackContextMenuSheet
import com.softify.feature.playlist.AddToPlaylistDialog
import com.softify.feature.playlist.PlaylistDetailScreen
import com.softify.feature.search.SearchScreen
import com.softify.feature.settings.SettingsScreen
import com.softify.playback.AutoplayCoordinator
import com.softify.playback.SoftifyPlaybackController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

object SoftifyAndroidApp {
    @Volatile
    var controller: SoftifyPlaybackController? = null
}

class MainActivity : ComponentActivity() {
    companion object {
        init {
            runCatching { System.loadLibrary("softify_capi") }
        }
    }

    private external fun initRustAudio(context: Context)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runCatching { initRustAudio(applicationContext) }
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1001)
        }

        val dbFile = File(filesDir, "softify.db")
        val autoEqCache = File(filesDir, "autoeq_index.md")
        setContent {
            val db = remember { SoftifyDatabase(dbFile) }
            val playlistDao = remember { PlaylistDao(dbFile) }
            val http = remember { HttpClientFactory.create() }
            val engine = remember { RustAudioEngine() }
            val autoEq = remember { AutoEqService(http, autoEqCache) }
            val updater = remember { GitHubReleaseUpdater(http) }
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
                    fetchArtistFallback = { seed -> searchEngine.search(seed.artist, limit = 12).results },
                )
            }
            val controller = remember {
                SoftifyPlaybackController(
                    engine = engine,
                    resolver = resolver,
                    lyricsProvider = lyricsProvider,
                    autoplay = autoplay,
                    db = db,
                    onTrackSkipped = feedback::recordSkip,
                    onTrackCompleted = feedback::recordCompletion,
                ).also {
                    SoftifyAndroidApp.controller = it
                }
            }

            val state by controller.state.collectAsState()
            val scope = rememberCoroutineScope()
            var tab by remember { mutableStateOf(MobileTab.HOME) }
            var showFullPlayer by remember { mutableStateOf(false) }
            var auroraGlass by remember { mutableStateOf(db.getSetting("aurora_glass") == "true") }
            var selectedMood by remember { mutableStateOf("All") }
            var searchResults by remember { mutableStateOf<List<Track>>(emptyList()) }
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
                controller.setOutputDeviceName(AndroidAudioDeviceProbe.activeOutputName(applicationContext))
                runCatching { startService(Intent(applicationContext, SoftifyMediaService::class.java)) }
            }
            LaunchedEffect(tab, state.positionMs / 2000L) {
                if (tab == MobileTab.AUDIO_LAB) {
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
            LaunchedEffect(state.currentTrack, state.likedIds) {
                likes = db.listLikes()
                history = db.listHistory()
            }
            LaunchedEffect(selectedMood, history.firstOrNull()?.id, likes.size) {
                isLoadingRecs = true
                homeRecommendations = recommendationEngine.generateHomeFeed(
                    mood = selectedMood,
                    history = history,
                    likes = likes,
                    desiredCount = 18,
                )
                isLoadingRecs = false
            }

            SoftifyTheme(auroraGlass = auroraGlass) {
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
                            tab = MobileTab.AUDIO_LAB
                        },
                    )
                }
                when {
                    showCarMode -> CarModeScreen(
                        state = state,
                        onTogglePlay = controller::togglePlayPause,
                        onPrev = controller::skipPrevious,
                        onNext = controller::skipNext,
                        onClose = { showCarMode = false },
                    )
                    showScreensaver -> ScreensaverScreen(
                        state = state,
                        onDismiss = { showScreensaver = false },
                    )
                    showFullPlayer && state.currentTrack != null -> FullScreenPlayerScreen(
                        state = state,
                        onClose = { showFullPlayer = false },
                        onOpenAudioLab = {
                            showFullPlayer = false
                            tab = MobileTab.AUDIO_LAB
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
                            scope.launch { artistTracks = ytMusic.search(artist, limit = 20) }
                        },
                        onOpenAlbum = { album, artist ->
                            showFullPlayer = false
                            openAlbum = album to artist
                            scope.launch { albumTracks = ytMusic.search("$album $artist", limit = 20) }
                        },
                        onQueueJumpTo = controller::jumpToQueueIndex,
                        onQueueReorder = controller::reorderQueue,
                        onQueueRemove = controller::removeFromQueue,
                        onQueueShuffleUpcoming = controller::shuffleUpcoming,
                        onQueueClearUpcoming = controller::clearUpcoming,
                    )
                    else -> Column(Modifier.fillMaxSize()) {
                        Box(Modifier.weight(1f)) {
                            val activePlaylist = openPlaylist
                            val activeArtist = openArtist
                            val activeAlbum = openAlbum
                            when {
                                activePlaylist != null -> PlaylistDetailScreen(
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
                                activeArtist != null -> ArtistDetailScreen(
                                    artistName = activeArtist,
                                    tracks = artistTracks,
                                    onBack = { openArtist = null },
                                    onPlayAll = controller::playQueue,
                                )
                                activeAlbum != null -> AlbumDetailScreen(
                                    albumTitle = activeAlbum.first,
                                    artistName = activeAlbum.second,
                                    tracks = albumTracks,
                                    onBack = { openAlbum = null },
                                    onPlayAll = controller::playQueue,
                                )
                                tab == MobileTab.HOME -> HomeScreen(
                                    recentTracks = history,
                                    selectedMood = selectedMood,
                                    onSelectMood = { mood ->
                                        selectedMood = if (selectedMood == mood) "All" else mood
                                    },
                                    onPlayTrack = controller::playSingle,
                                    onOpenAudioLab = { tab = MobileTab.AUDIO_LAB },
                                    onOpenWrapped = { showWrapped = true },
                                    onTrackMenu = { menuTrack = it },
                                    onOpenArtist = { artist ->
                                        openArtist = artist
                                        scope.launch { artistTracks = searchEngine.search(artist, limit = 20).results }
                                    },
                                    recommendedTracks = homeRecommendations,
                                    isLoadingRecommendations = isLoadingRecs,
                                )
                                tab == MobileTab.SEARCH -> SearchScreen(
                                    results = searchResults,
                                    isSearching = isSearching,
                                    suggestions = searchSuggestions,
                                    recentQueries = recentQueries,
                                    onQueryChange = { q ->
                                        if (q.length < 2) {
                                            searchSuggestions = emptyList()
                                        } else {
                                            scope.launch { searchSuggestions = searchEngine.suggest(q, limit = 6) }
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
                                        scope.launch {
                                            isSearching = true
                                            searchResults = searchEngine.search(q, limit = 30).results
                                            isSearching = false
                                        }
                                    },
                                    onPlayTrack = controller::playSingle,
                                    onAddToQueue = controller::addToQueue,
                                    onAddToPlaylist = { playlistPickerTrack = it },
                                    onTrackMenu = { menuTrack = it },
                                )
                                tab == MobileTab.LIBRARY -> LibraryScreen(
                                    likes = likes,
                                    history = history,
                                    queue = state.queue,
                                    onPlayTrack = controller::playSingle,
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
                                )
                                tab == MobileTab.AUDIO_LAB -> AudioLabScreen(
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
                                tab == MobileTab.SETTINGS -> SettingsScreen(
                                    auroraGlass = auroraGlass,
                                    rustEngineActive = engine.isAvailable,
                                    onToggleAuroraGlass = { enabled ->
                                        auroraGlass = enabled
                                        db.setSetting("aurora_glass", enabled.toString())
                                    },
                                    onOpenAudioLab = { tab = MobileTab.AUDIO_LAB },
                                    onCheckUpdates = updater::checkLatest,
                                    onOpenWrapped = { showWrapped = true },
                                )
                            }
                        }
                        MobileMiniPlayer(
                            state = state,
                            onOpenFullPlayer = { showFullPlayer = true },
                            onTogglePlay = controller::togglePlayPause,
                            onNext = controller::skipNext,
                            onToggleLike = { state.currentTrack?.let(controller::toggleLike) },
                        )
                        MobileBottomNav(
                            selected = tab,
                            onSelect = {
                                openPlaylist = null
                                openArtist = null
                                openAlbum = null
                                tab = it
                            },
                        )
                    }
                }
            }
        }
    }
}

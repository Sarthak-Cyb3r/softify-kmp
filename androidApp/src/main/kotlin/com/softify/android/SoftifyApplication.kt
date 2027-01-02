package com.softify.android

import android.app.Application
import com.softify.core.database.PlaylistDao
import com.softify.core.database.SoftifyDatabase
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
import com.softify.data.resolvers.SaavnResolver
import com.softify.data.resolvers.YtMusicResolver
import com.softify.data.search.CompositeSearchEngine
import com.softify.data.search.MonochromeSearchProvider
import com.softify.data.search.SaavnSearchProvider
import com.softify.data.search.YtMusicSearchProvider
import com.softify.data.updater.GitHubReleaseUpdater
import com.softify.playback.AutoplayCoordinator
import com.softify.playback.SoftifyPlaybackController
import io.ktor.client.HttpClient
import java.io.File

/**
 * Process-scoped owner for database, HTTP pool, Rust engine, and playback controller
 * so configuration changes / Activity recreations never leak resources or interrupt playback.
 */
class SoftifyApplication : Application() {
    lateinit var db: SoftifyDatabase
        private set
    lateinit var playlistDao: PlaylistDao
        private set
    lateinit var http: HttpClient
        private set
    lateinit var engine: RustAudioEngine
        private set
    lateinit var autoEq: AutoEqService
        private set
    lateinit var updater: GitHubReleaseUpdater
        private set
    lateinit var ytMusic: YtMusicResolver
        private set
    lateinit var searchEngine: CompositeSearchEngine
        private set
    lateinit var recommendationEngine: RecommendationEngine
        private set
    lateinit var controller: SoftifyPlaybackController
        private set

    override fun onCreate() {
        super.onCreate()
        val dbFile = File(filesDir, "softify.db")
        val autoEqCache = File(filesDir, "autoeq_index.md")
        db = SoftifyDatabase(dbFile)
        playlistDao = PlaylistDao(dbFile)
        http = HttpClientFactory.create()
        engine = RustAudioEngine()
        autoEq = AutoEqService(http, autoEqCache)
        updater = GitHubReleaseUpdater(http)

        val scoreMatch: (Track, String, String, Long, String) -> Float = { target, title, artists, durMs, album ->
            engine.matchTrackScore(
                target.title, target.artist, target.durationMs, target.album.orEmpty(),
                title, artists, durMs, album,
            )
        }
        ytMusic = YtMusicResolver(http)
        val saavn = SaavnResolver(http, scoreMatch)
        val monochrome = MonochromeResolver(http) { db.listMonochromeServers() }
        val resolver = HybridStreamResolver(monochrome, saavn, ytMusic)
        val ytSearch = YtMusicSearchProvider(http)
        val saavnSearch = SaavnSearchProvider(http)
        val monoSearch = MonochromeSearchProvider(http) { db.listMonochromeServers() }
        val ytRadio = YtMusicRadioProvider(http)
        searchEngine = CompositeSearchEngine(
            ytSearch = ytSearch::searchTracks,
            saavnSearch = saavnSearch::searchTracks,
            monochromeSearch = monoSearch::searchTracks,
            ytSuggest = ytSearch::suggest,
            scoreMatch = scoreMatch,
        )
        val feedback = SessionFeedbackTracker()
        recommendationEngine = RecommendationEngine(
            fetchYtRadio = ytRadio::fetchUpNext,
            fetchSaavnRadio = saavnSearch::recommendations,
            searchCatalog = ytSearch::searchTracks,
            feedback = feedback,
        )
        val lrcLib = LrcLibProvider(http)
        val simpMusic = SimpMusicProvider(http, lrcLib)
        val unison = UnisonProvider(http, lrcLib)
        val lyricsPlus = LyricsPlusProvider(http)
        val netEase = NetEaseProvider(http, lrcLib, scoreMatch)
        val kugou = KugouProvider(http, lrcLib)
        val saavnLyrics = SaavnLyricsProvider(http, scoreMatch)
        val genius = GeniusProvider(http, scoreMatch)
        val lyricsProvider = CompositeLyricsProvider(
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
        val autoplay = AutoplayCoordinator(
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
        controller = SoftifyPlaybackController(
            engine = engine,
            resolver = resolver,
            lyricsProvider = lyricsProvider,
            autoplay = autoplay,
            db = db,
            onTrackSkipped = feedback::recordSkip,
            onTrackCompleted = feedback::recordCompletion,
        )
        SoftifyAndroidApp.controller = controller
    }

    override fun onTerminate() {
        runCatching { controller.close() }
        runCatching { playlistDao.close() }
        runCatching { http.close() }
        super.onTerminate()
    }
}

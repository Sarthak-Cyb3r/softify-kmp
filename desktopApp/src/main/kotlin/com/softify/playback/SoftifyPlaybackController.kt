package com.softify.playback

import com.softify.core.database.SoftifyDatabase
import com.softify.core.model.AudioLabConfig
import com.softify.core.model.AudioLabPersistence
import com.softify.core.model.RepeatMode
import com.softify.core.model.SessionSnapshot
import com.softify.core.model.StreamInfo
import com.softify.core.model.SyncedLyrics
import com.softify.core.model.Track
import com.softify.core.native.EngineStatus
import com.softify.core.native.RustAudioEngine
import com.softify.data.artwork.SpotifyArtworkResolver
import com.softify.data.lyrics.CompositeLyricsProvider
import com.softify.data.resolvers.HybridStreamResolver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class PlaybackUiState(
    val currentTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val volume: Float = 1f,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val shuffleEnabled: Boolean = false,
    val autoPlayEnabled: Boolean = true,
    val activeStream: StreamInfo? = null,
    val lyrics: SyncedLyrics? = null,
    val audioLab: AudioLabConfig = AudioLabConfig(),
    val outputDeviceName: String = "System Output",
    val likedIds: Set<String> = emptySet(),
    val error: String? = null,
)

class SoftifyPlaybackController(
    private val engine: RustAudioEngine,
    private val resolver: HybridStreamResolver,
    private val lyricsProvider: CompositeLyricsProvider,
    private val autoplay: AutoplayCoordinator,
    private val db: SoftifyDatabase,
    private val spotifyArtwork: SpotifyArtworkResolver? = null,
    private val autoplayRecovery: AutoplayRecovery? = null,
    private val onTrackSkipped: (Track) -> Unit = {},
    private val onTrackCompleted: (Track) -> Unit = {},
    private val onTrackEndedCheck: () -> Boolean = { false },
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val queueManager = QueueManager()
    private val advanceMutex = Mutex()
    private var playJob: Job? = null
    private var prefetchJob: Job? = null
    private var radioJob: Job? = null
    @Volatile private var activePlayGen: Long = 0L
    @Volatile private var lastEngineSeq: Long = 0L
    @Volatile private var expectingInitialSeq: Boolean = false
    @Volatile private var hasLoadedCurrentStream: Boolean = false
    @Volatile private var lastPersistMs: Long = 0L
    @Volatile private var retryAttemptsForTrack: Int = 0
    @Volatile private var lastRetryMs: Long = 0L
    @Volatile private var userPaused: Boolean = false
    @Volatile private var isRetrying: Boolean = false
    @Volatile private var consecutiveStreamSkips: Int = 0
    @Volatile private var autoplayBufferInFlight: Boolean = false
    @Volatile private var prefetchedTrackId: String? = null
    @Volatile private var prefetchedStream: StreamInfo? = null

    private val initialAudioLab = AudioLabPersistence.decode(db.getSetting(KEY_AUDIO_LAB))
    private val initialSession = SessionSnapshot.decode(db.getSetting(KEY_SESSION))

    private val _state = MutableStateFlow(
        PlaybackUiState(
            currentTrack = initialSession?.currentTrack,
            queue = initialSession?.queue ?: emptyList(),
            currentIndex = initialSession?.currentIndex ?: -1,
            positionMs = initialSession?.positionMs ?: 0L,
            durationMs = initialSession?.currentTrack?.durationMs ?: 0L,
            audioLab = initialAudioLab,
            likedIds = db.listLikes().map { it.id }.toSet(),
        ),
    )
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    init {
        // Apply saved Audio Lab DSP immediately on startup so effects work before opening Audio Lab
        engine.applyAudioLab(initialAudioLab)
        if (initialSession != null) {
            val cachedQueue = initialSession.queue.map { spotifyArtwork?.applyCached(it) ?: it }
            queueManager.setQueue(cachedQueue, initialSession.currentIndex)
            val cur = queueManager.currentTrack
            _state.value = _state.value.copy(currentTrack = cur, queue = cachedQueue)
            cur?.let {
                fetchLyricsFor(it)
                resolveSpotifyCoverFor(it)
            }
        }
        scope.launch {
            engine.snapshot.collect { snap ->
                val cur = _state.value
                if (snap.trackSeq != lastEngineSeq && snap.status == EngineStatus.PLAYING) {
                    lastEngineSeq = snap.trackSeq
                    retryAttemptsForTrack = 0
                    isRetrying = false
                    consecutiveStreamSkips = 0
                    if (expectingInitialSeq) {
                        expectingInitialSeq = false
                        prefetchedTrackId = null
                        prefetchedStream = null
                    } else {
                        onNaturalTrackAdvance()
                    }
                } else if (snap.status == EngineStatus.PLAYING && expectingInitialSeq) {
                    expectingInitialSeq = false
                } else if (snap.status == EngineStatus.STOPPED && cur.isPlaying && !userPaused && !expectingInitialSeq) {
                    val effectiveDur = if (snap.durationMs > 0L) snap.durationMs else cur.durationMs
                    val nearEnd = effectiveDur > 0L && snap.positionMs + EOF_MARGIN_MS >= effectiveDur
                    val prematureStop = effectiveDur > 20_000L && !nearEnd
                    if (prematureStop && retryAttemptsForTrack < MAX_RETRY_ATTEMPTS) {
                        retryCurrentFresh(snap.positionMs)
                    } else if (!isRetrying) {
                        onNaturalTrackAdvance()
                    }
                } else if (snap.status == EngineStatus.ERROR && cur.currentTrack != null && !userPaused && !expectingInitialSeq) {
                    val effectiveDur = if (snap.durationMs > 0L) snap.durationMs else cur.durationMs
                    val nearEnd = effectiveDur > 0L && snap.positionMs + EOF_MARGIN_MS >= effectiveDur
                    if (nearEnd || retryAttemptsForTrack >= MAX_RETRY_ATTEMPTS) {
                        onNaturalTrackAdvance()
                    } else {
                        retryCurrentFresh(snap.positionMs)
                    }
                }
                _state.update { s ->
                    s.copy(
                        isPlaying = snap.status == EngineStatus.PLAYING || snap.status == EngineStatus.BUFFERING,
                        isBuffering = snap.status == EngineStatus.BUFFERING,
                        positionMs = snap.positionMs,
                        durationMs = if (snap.durationMs > 0L) snap.durationMs else s.durationMs,
                        error = snap.lastError,
                    )
                }
                val now = System.currentTimeMillis()
                if (snap.status == EngineStatus.PLAYING && now - lastPersistMs > 5_000L) {
                    lastPersistMs = now
                    persistSession()
                }
            }
        }
    }

    fun setOutputDeviceName(name: String) {
        _state.value = _state.value.copy(outputDeviceName = name)
    }

    fun playSingle(track: Track) {
        queueManager.playSingle(track)
        syncQueue()
        loadCurrent()
    }

    fun playQueue(tracks: List<Track>, startIndex: Int = 0) {
        queueManager.setQueue(tracks, startIndex)
        syncQueue()
        loadCurrent()
    }

    fun replaceLyrics(lyrics: SyncedLyrics) {
        if (_state.value.currentTrack?.id == lyrics.trackId) {
            db.saveLyrics(lyrics)
            _state.value = _state.value.copy(lyrics = lyrics)
        }
    }

    fun startRadio(seed: Track) {
        radioJob?.cancel()
        val cached = spotifyArtwork?.applyCached(seed) ?: seed
        queueManager.playSingle(cached)
        syncQueue()
        loadCurrent()
        radioJob = scope.launch {
            val recs = fetchAutoplayTracks(cached)
            if (recs.isNotEmpty() && queueManager.currentTrack?.id == cached.id) {
                queueManager.appendRecommendations(recs)
                syncQueue()
                prefetchNext()
            }
        }
    }

    fun pauseForSleepTimer() {
        userPaused = true
        engine.pause()
        _state.value = _state.value.copy(isPlaying = false)
        persistSession()
    }

    fun addToQueue(track: Track) {
        val becameNext = queueManager.addToQueue(spotifyArtwork?.applyCached(track) ?: track)
        syncQueue()
        if (becameNext) prefetchNext()
    }

    fun playNext(track: Track) {
        queueManager.playNext(spotifyArtwork?.applyCached(track) ?: track)
        syncQueue()
        prefetchNext()
    }

    fun togglePlayPause() {
        val cur = _state.value
        if (cur.isPlaying) {
            userPaused = true
            engine.pause()
            _state.value = cur.copy(isPlaying = false)
            persistSession()
        } else if (cur.currentTrack != null) {
            userPaused = false
            if (!hasLoadedCurrentStream) {
                loadCurrent(resumePosMs = cur.positionMs)
            } else {
                engine.resume()
                _state.value = cur.copy(isPlaying = true)
            }
        }
    }

    fun seekTo(positionMs: Long) {
        val target = positionMs.coerceAtLeast(0L)
        if (hasLoadedCurrentStream) engine.seek(target)
        _state.value = _state.value.copy(positionMs = target)
        persistSession()
    }

    fun setVolume(vol: Float) {
        val clamped = vol.coerceIn(0f, 1f)
        engine.setVolume(clamped)
        _state.value = _state.value.copy(volume = clamped)
    }

    fun toggleLike(track: Track) {
        val liked = db.toggleLike(track)
        val set = _state.value.likedIds.toMutableSet()
        if (liked) set.add(track.id) else set.remove(track.id)
        _state.value = _state.value.copy(likedIds = set)
    }

    fun cycleRepeatMode() {
        val next = when (queueManager.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        queueManager.repeatMode = next
        _state.value = _state.value.copy(repeatMode = next)
        if (next == RepeatMode.ONE || next == RepeatMode.ALL) prefetchNext()
    }

    fun toggleShuffle() {
        val enabled = queueManager.toggleShuffle()
        _state.value = _state.value.copy(
            shuffleEnabled = enabled,
            queue = queueManager.queue,
            currentIndex = queueManager.currentIndex,
        )
        prefetchNext()
    }

    fun updateAudioLab(config: AudioLabConfig) {
        engine.applyAudioLab(config)
        _state.value = _state.value.copy(audioLab = config)
        runCatching { db.setSetting(KEY_AUDIO_LAB, AudioLabPersistence.encode(config)) }
    }

    fun setAuditionOriginal(dry: Boolean) {
        val cfg = _state.value.audioLab
        if (dry) {
            engine.applyAudioLab(
                cfg.copy(
                    eqEnabled = false,
                    widening3dEnabled = false,
                    eightDEnabled = false,
                    reverbEnabled = false,
                    monoEnabled = false,
                    loudnessContour = false,
                    crossfeedEnabled = false,
                    pitchSemitones = 0f,
                    vocalMode = 0,
                ),
            )
        } else {
            engine.applyAudioLab(cfg)
        }
    }

    fun reorderQueue(from: Int, to: Int) {
        queueManager.reorder(from, to)
        syncQueue()
        prefetchNext()
    }

    fun removeFromQueue(index: Int) {
        val wasCurrent = index == queueManager.currentIndex
        queueManager.removeAt(index)
        syncQueue()
        if (wasCurrent) {
            if (queueManager.currentTrack != null) loadCurrent() else engine.stop()
        } else {
            prefetchNext()
        }
    }

    fun jumpToQueueIndex(index: Int) {
        if (queueManager.jumpTo(index) != null) {
            syncQueue()
            loadCurrent()
        }
    }

    fun clearUpcoming() {
        queueManager.clearUpcoming()
        syncQueue()
        engine.clearNext()
    }

    fun shuffleUpcoming() {
        queueManager.shuffleUpcoming()
        syncQueue()
        prefetchNext()
    }

    fun skipNext() {
        scope.launch {
            advanceMutex.withLock {
                val skipped = queueManager.currentTrack
                val pos = _state.value.positionMs
                val dur = _state.value.durationMs
                if (skipped != null && (pos < 30_000L || (dur > 0L && pos * 4 < dur))) {
                    onTrackSkipped(skipped)
                }
                val next = queueManager.advanceNext()
                if (next != null) {
                    syncQueue()
                    loadCurrent()
                    return@withLock
                }
                val seed = queueManager.currentTrack
                if (_state.value.autoPlayEnabled && seed != null) {
                    val recs = fetchAutoplayTracks(seed)
                    val appended = queueManager.appendRecommendations(recs)
                    if (appended.isNotEmpty() && queueManager.advanceNext() != null) {
                        syncQueue()
                        loadCurrent()
                        return@withLock
                    }
                }
                engine.stop()
                _state.value = _state.value.copy(isPlaying = false)
            }
        }
    }

    fun skipPrevious() {
        if (_state.value.positionMs > 3_000L) {
            seekTo(0L)
            return
        }
        scope.launch {
            advanceMutex.withLock {
                queueManager.advancePrevious()
                syncQueue()
                loadCurrent()
            }
        }
    }

    private fun onNaturalTrackAdvance() {
        scope.launch {
            advanceMutex.withLock {
                queueManager.currentTrack?.let(onTrackCompleted)
                if (onTrackEndedCheck()) {
                    pauseForSleepTimer()
                    return@withLock
                }
                val promotedId = prefetchedTrackId
                val next = if (promotedId != null && queueManager.peekNext()?.id != promotedId) {
                    val jumpIdx = queueManager.queue.indexOfFirst { it.id == promotedId }
                    if (jumpIdx > queueManager.currentIndex) queueManager.jumpTo(jumpIdx) else queueManager.advanceNext()
                } else {
                    queueManager.advanceNext()
                }
                if (next != null) {
                    val promotedStream = if (prefetchedTrackId == next.id) prefetchedStream else null
                    prefetchedTrackId = null
                    prefetchedStream = null
                    syncQueue()
                    if (promotedStream != null) {
                        _state.value = _state.value.copy(activeStream = promotedStream)
                    }
                    db.recordHistory(next)
                    if (queueManager.peekNext() != null) prefetchNext()
                    ensureAutoplayBuffer(next)
                    fetchLyricsFor(next)
                    resolveSpotifyCoverFor(next)
                    return@withLock
                }
                val seed = queueManager.currentTrack
                if (_state.value.autoPlayEnabled && seed != null) {
                    val recs = fetchAutoplayTracks(seed)
                    val appended = queueManager.appendRecommendations(recs)
                    if (appended.isNotEmpty() && queueManager.advanceNext() != null) {
                        syncQueue()
                        loadCurrent()
                        return@withLock
                    }
                }
                // Autoplay failed or exhausted: stop cleanly so EOF never loops.
                engine.clearNext()
                engine.stop()
                hasLoadedCurrentStream = false
                isRetrying = false
                _state.value = _state.value.copy(isPlaying = false, isBuffering = false, error = null)
            }
        }
    }

    private fun loadCurrent(resumePosMs: Long = 0L) {
        val track = queueManager.currentTrack ?: return
        val gen = ++activePlayGen
        playJob?.cancel()
        engine.clearNext()
        hasLoadedCurrentStream = true
        expectingInitialSeq = true
        userPaused = false
        retryAttemptsForTrack = 0
        isRetrying = false
        prefetchedTrackId = null
        prefetchedStream = null
        val preTrack = spotifyArtwork?.applyCached(track) ?: track
        _state.value = _state.value.copy(
            currentTrack = preTrack,
            positionMs = resumePosMs.coerceAtLeast(0L),
            durationMs = track.durationMs,
            isBuffering = true,
            lyrics = null,
            error = null,
        )
        fetchLyricsFor(track)
        resolveSpotifyCoverFor(track)
        persistSession()
        playJob = scope.launch {
            val stream = resolver.resolve(track)
            if (gen != activePlayGen || userPaused) return@launch
            if (stream == null) {
                hasLoadedCurrentStream = false
                if (_state.value.autoPlayEnabled && consecutiveStreamSkips < MAX_CONSECUTIVE_STREAM_SKIPS) {
                    consecutiveStreamSkips += 1
                    onNaturalTrackAdvance()
                } else {
                    consecutiveStreamSkips = 0
                    _state.update { it.copy(isBuffering = false, error = "Stream unavailable") }
                }
                return@launch
            }
            consecutiveStreamSkips = 0
            _state.update { it.copy(activeStream = stream) }
            val loaded = engine.loadAndPlay(stream, track.durationMs)
            if (!loaded) {
                hasLoadedCurrentStream = false
                _state.update { it.copy(isBuffering = false, isPlaying = false, error = "Audio engine unavailable") }
                return@launch
            }
            if (resumePosMs > 1_000L) {
                engine.seek(resumePosMs)
            }
            db.recordHistory(track)
            prefetchNext()
            ensureAutoplayBuffer(track)
        }
    }

    private fun retryCurrentFresh(resumePosMs: Long) {
        val track = queueManager.currentTrack ?: return
        val curDur = _state.value.durationMs
        if (curDur > 0L && resumePosMs + EOF_MARGIN_MS >= curDur) {
            onNaturalTrackAdvance()
            return
        }
        val now = System.currentTimeMillis()
        val backoffMs = when (retryAttemptsForTrack) {
            0 -> 400L
            1 -> 1_200L
            else -> 2_500L
        }
        if (isRetrying || retryAttemptsForTrack >= MAX_RETRY_ATTEMPTS || now - lastRetryMs < backoffMs) return
        retryAttemptsForTrack += 1
        lastRetryMs = now
        isRetrying = true
        val gen = ++activePlayGen
        expectingInitialSeq = true
        playJob?.cancel()
        playJob = scope.launch {
            try {
                kotlinx.coroutines.delay(backoffMs)
                if (gen != activePlayGen || userPaused) return@launch
                val stream = resolver.resolve(track, forceFresh = true) ?: run {
                    onNaturalTrackAdvance()
                    return@launch
                }
                if (gen != activePlayGen || userPaused) return@launch
                _state.value = _state.value.copy(activeStream = stream)
                if (engine.loadAndPlay(stream, track.durationMs) && resumePosMs > 1_000L) {
                    engine.seek(resumePosMs)
                }
            } finally {
                if (gen == activePlayGen) isRetrying = false
            }
        }
    }

    private fun prefetchNext() {
        val next = queueManager.peekNext() ?: run {
            prefetchJob?.cancel()
            prefetchedTrackId = null
            prefetchedStream = null
            engine.clearNext()
            return
        }
        prefetchJob?.cancel()
        prefetchJob = scope.launch {
            val stream = resolver.resolve(next)
            if (stream != null && queueManager.peekNext()?.id == next.id) {
                prefetchedTrackId = next.id
                prefetchedStream = stream
                engine.queueNext(stream, next.durationMs)
                return@launch
            }
            // Fallback: if next track fails to resolve, pre-queue the track right after it so autoplay keeps flowing.
            val fallback = queueManager.queue.getOrNull(queueManager.currentIndex + 2) ?: return@launch
            val fbStream = resolver.resolve(fallback) ?: return@launch
            if (queueManager.currentTrack != null) {
                prefetchedTrackId = fallback.id
                prefetchedStream = fbStream
                engine.queueNext(fbStream, fallback.durationMs)
            }
        }
    }

    private suspend fun fetchAutoplayTracks(seed: Track): List<Track> =
        autoplayRecovery?.fetchFreshBatch(seed, queueManager.queue)
            ?: autoplay.fetchNextTracks(seed, queueManager.queue)

    private fun ensureAutoplayBuffer(seed: Track) {
        if (!_state.value.autoPlayEnabled || queueManager.repeatMode != RepeatMode.OFF) return
        val remaining = queueManager.queue.lastIndex - queueManager.currentIndex
        if (remaining > 2 || autoplayBufferInFlight) return
        autoplayBufferInFlight = true
        scope.launch {
            try {
                val recs = fetchAutoplayTracks(seed)
                val appended = queueManager.appendRecommendations(recs)
                if (appended.isNotEmpty()) {
                    syncQueue()
                    prefetchNext()
                }
            } finally {
                autoplayBufferInFlight = false
            }
        }
    }

    private fun resolveSpotifyCoverFor(track: Track) {
        val art = spotifyArtwork ?: return
        scope.launch {
            val spUrl = art.resolveCoverUrl(track) ?: return@launch
            queueManager.updateCover(track.id, spUrl)
            _state.update { cur ->
                val updatedQueue = cur.queue.map { if (it.id == track.id) it.copy(coverUrl = spUrl) else it }
                val updatedCurrent = if (cur.currentTrack?.id == track.id) cur.currentTrack.copy(coverUrl = spUrl) else cur.currentTrack
                cur.copy(currentTrack = updatedCurrent, queue = updatedQueue)
            }
        }
    }

    private fun fetchLyricsFor(track: Track) {
        scope.launch {
            val cached = db.getCachedLyrics(track.id)
            if (cached != null && cached.isSynced) {
                if (_state.value.currentTrack?.id == track.id) {
                    _state.value = _state.value.copy(lyrics = cached)
                }
                return@launch
            }
            val live = lyricsProvider.getLyrics(track)
            if (live != null) {
                db.saveLyrics(live)
                if (_state.value.currentTrack?.id == track.id) {
                    _state.value = _state.value.copy(lyrics = live)
                }
            } else if (cached != null && _state.value.currentTrack?.id == track.id) {
                _state.value = _state.value.copy(lyrics = cached)
            }
        }
    }

    private fun syncQueue() {
        _state.value = _state.value.copy(
            queue = queueManager.queue,
            currentIndex = queueManager.currentIndex,
            currentTrack = queueManager.currentTrack,
        )
    }

    private fun persistSession() {
        val q = queueManager.queue
        if (q.isEmpty()) return
        val maxWindow = 100
        val idx = queueManager.currentIndex.coerceIn(0, q.lastIndex)
        val start = if (q.size <= maxWindow) 0 else (idx - maxWindow / 2).coerceIn(0, q.size - maxWindow)
        val windowed = q.subList(start, (start + maxWindow).coerceAtMost(q.size))
        val snap = SessionSnapshot(
            queue = windowed,
            currentIndex = (idx - start).coerceIn(0, windowed.lastIndex),
            positionMs = _state.value.positionMs.coerceAtLeast(0L),
        )
        runCatching { db.setSetting(KEY_SESSION, SessionSnapshot.encode(snap)) }
    }

    fun close() {
        persistSession()
        radioJob?.cancel()
        playJob?.cancel()
        prefetchJob?.cancel()
        scope.cancel()
        engine.close()
        db.close()
    }

    companion object {
        const val KEY_AUDIO_LAB = "audio_lab_config"
        const val KEY_SESSION = "playback_session"
        private const val EOF_MARGIN_MS = 15_000L
        private const val MAX_RETRY_ATTEMPTS = 3
        private const val MAX_CONSECUTIVE_STREAM_SKIPS = 3
    }
}

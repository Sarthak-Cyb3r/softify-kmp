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
import com.softify.data.lyrics.CompositeLyricsProvider
import com.softify.data.resolvers.HybridStreamResolver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
    private val onTrackSkipped: (Track) -> Unit = {},
    private val onTrackCompleted: (Track) -> Unit = {},
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val queueManager = QueueManager()
    private val advanceMutex = Mutex()
    private var playJob: Job? = null
    private var prefetchJob: Job? = null
    private var activePlayGen: Long = 0L
    private var lastEngineSeq: Long = 0L
    private var expectingInitialSeq: Boolean = false
    private var hasLoadedCurrentStream: Boolean = false
    private var lastPersistMs: Long = 0L
    private var retryAttemptsForTrack: Int = 0
    private var lastRetryMs: Long = 0L
    private var userPaused: Boolean = false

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
            queueManager.setQueue(initialSession.queue, initialSession.currentIndex)
            initialSession.currentTrack?.let(::fetchLyricsFor)
        }
        scope.launch {
            engine.snapshot.collect { snap ->
                val cur = _state.value
                if (snap.trackSeq != lastEngineSeq && snap.status == EngineStatus.PLAYING) {
                    lastEngineSeq = snap.trackSeq
                    retryAttemptsForTrack = 0
                    if (expectingInitialSeq) {
                        expectingInitialSeq = false
                    } else {
                        onNaturalTrackAdvance()
                    }
                } else if (snap.status == EngineStatus.PLAYING && expectingInitialSeq) {
                    expectingInitialSeq = false
                } else if (snap.status == EngineStatus.STOPPED && cur.isPlaying && !userPaused && !expectingInitialSeq) {
                    val prematureStop = cur.durationMs > 20_000L && snap.positionMs + 8_000L < cur.durationMs
                    if (prematureStop && retryAttemptsForTrack < 4) {
                        retryCurrentFresh(snap.positionMs)
                    } else {
                        onNaturalTrackAdvance()
                    }
                } else if (snap.status == EngineStatus.ERROR && cur.currentTrack != null && !userPaused && !expectingInitialSeq) {
                    retryCurrentFresh(snap.positionMs)
                }
                _state.value = _state.value.copy(
                    isPlaying = snap.status == EngineStatus.PLAYING || snap.status == EngineStatus.BUFFERING,
                    isBuffering = snap.status == EngineStatus.BUFFERING,
                    positionMs = snap.positionMs,
                    durationMs = if (snap.durationMs > 0L) snap.durationMs else cur.durationMs,
                    error = snap.lastError,
                )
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

    fun addToQueue(track: Track) {
        val becameNext = queueManager.addToQueue(track)
        syncQueue()
        if (becameNext) prefetchNext()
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
        if (next == RepeatMode.ALL) prefetchNext()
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
                    val recs = autoplay.fetchNextTracks(seed, queueManager.queue)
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
        queueManager.advancePrevious()
        syncQueue()
        loadCurrent()
    }

    private fun onNaturalTrackAdvance() {
        scope.launch {
            advanceMutex.withLock {
                queueManager.currentTrack?.let(onTrackCompleted)
                val next = queueManager.advanceNext()
                if (next != null) {
                    syncQueue()
                    if (queueManager.peekNext() != null) prefetchNext()
                    fetchLyricsFor(next)
                    return@withLock
                }
                val seed = queueManager.currentTrack
                if (_state.value.autoPlayEnabled && seed != null) {
                    val recs = autoplay.fetchNextTracks(seed, queueManager.queue)
                    val appended = queueManager.appendRecommendations(recs)
                    if (appended.isNotEmpty() && queueManager.advanceNext() != null) {
                        syncQueue()
                        loadCurrent()
                        return@withLock
                    }
                }
                _state.value = _state.value.copy(isPlaying = false)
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
        _state.value = _state.value.copy(
            currentTrack = track,
            positionMs = resumePosMs.coerceAtLeast(0L),
            durationMs = track.durationMs,
            isBuffering = true,
            lyrics = null,
            error = null,
        )
        fetchLyricsFor(track)
        persistSession()
        playJob = scope.launch {
            val stream = resolver.resolve(track)
            if (gen != activePlayGen) return@launch
            if (stream == null) {
                hasLoadedCurrentStream = false
                _state.value = _state.value.copy(isBuffering = false, error = "Stream unavailable")
                return@launch
            }
            _state.value = _state.value.copy(activeStream = stream)
            val loaded = engine.loadAndPlay(stream, track.durationMs)
            if (loaded && resumePosMs > 1_000L) {
                engine.seek(resumePosMs)
            }
            db.recordHistory(track)
            prefetchNext()
            ensureAutoplayBuffer(track)
        }
    }

    private fun retryCurrentFresh(resumePosMs: Long) {
        val track = queueManager.currentTrack ?: return
        val now = System.currentTimeMillis()
        val backoffMs = when (retryAttemptsForTrack) {
            0 -> 400L
            1 -> 1_200L
            else -> 2_500L
        }
        if (retryAttemptsForTrack >= 4 || now - lastRetryMs < backoffMs) return
        retryAttemptsForTrack += 1
        lastRetryMs = now
        val gen = ++activePlayGen
        expectingInitialSeq = true
        playJob?.cancel()
        playJob = scope.launch {
            kotlinx.coroutines.delay(backoffMs)
            if (gen != activePlayGen || userPaused) return@launch
            val stream = resolver.resolve(track, forceFresh = true) ?: return@launch
            if (gen != activePlayGen || userPaused) return@launch
            _state.value = _state.value.copy(activeStream = stream)
            if (engine.loadAndPlay(stream, track.durationMs) && resumePosMs > 1_000L) {
                engine.seek(resumePosMs)
            }
        }
    }

    private fun prefetchNext() {
        val next = queueManager.peekNext() ?: return
        prefetchJob?.cancel()
        prefetchJob = scope.launch {
            val stream = resolver.resolve(next) ?: return@launch
            if (queueManager.peekNext()?.id == next.id) {
                engine.queueNext(stream, next.durationMs)
            }
        }
    }

    private fun ensureAutoplayBuffer(seed: Track) {
        if (!_state.value.autoPlayEnabled || queueManager.repeatMode != RepeatMode.OFF) return
        val remaining = queueManager.queue.lastIndex - queueManager.currentIndex
        if (remaining > 1) return
        scope.launch {
            val recs = autoplay.fetchNextTracks(seed, queueManager.queue)
            val appended = queueManager.appendRecommendations(recs)
            if (appended.isNotEmpty()) {
                syncQueue()
                prefetchNext()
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
        val snap = SessionSnapshot(
            queue = q.take(100),
            currentIndex = queueManager.currentIndex.coerceIn(0, (q.size.coerceAtMost(100) - 1)),
            positionMs = _state.value.positionMs.coerceAtLeast(0L),
        )
        runCatching { db.setSetting(KEY_SESSION, SessionSnapshot.encode(snap)) }
    }

    fun close() {
        persistSession()
        playJob?.cancel()
        prefetchJob?.cancel()
        engine.close()
        db.close()
    }

    companion object {
        const val KEY_AUDIO_LAB = "audio_lab_config"
        const val KEY_SESSION = "playback_session"
    }
}

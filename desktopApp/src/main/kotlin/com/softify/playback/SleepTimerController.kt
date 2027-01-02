package com.softify.playback

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Isolated Sleep Timer controller (`Off`, fixed minutes, or `End of track`).
 */
class SleepTimerController(
    private val onExpire: () -> Unit,
) {
    private val lock = Any()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var timerJob: Job? = null

    private val _remainingSeconds = MutableStateFlow<Long?>(null)
    val remainingSeconds: StateFlow<Long?> = _remainingSeconds.asStateFlow()

    private val _stopAtEndOfTrack = MutableStateFlow(false)
    val stopAtEndOfTrack: StateFlow<Boolean> = _stopAtEndOfTrack.asStateFlow()

    fun setMinutes(minutes: Int) {
        synchronized(lock) {
            cancelLocked()
            if (minutes <= 0) return
            val endNano = System.nanoTime() + minutes.toLong() * 60L * 1_000_000_000L
            timerJob = scope.launch {
                while (isActive) {
                    val leftSec = ((endNano - System.nanoTime()).coerceAtLeast(0L) + 999_999_999L) / 1_000_000_000L
                    _remainingSeconds.value = leftSec
                    if (leftSec <= 0L) {
                        synchronized(lock) {
                            _remainingSeconds.value = null
                            timerJob = null
                        }
                        onExpire()
                        break
                    }
                    delay(1_000L)
                }
            }
        }
    }

    fun setEndOfTrack(enabled: Boolean) {
        synchronized(lock) {
            cancelLocked()
            _stopAtEndOfTrack.value = enabled
        }
    }

    fun onTrackEnded(): Boolean {
        val expired = synchronized(lock) {
            if (!_stopAtEndOfTrack.value) return false
            _stopAtEndOfTrack.value = false
            true
        }
        if (expired) onExpire()
        return expired
    }

    fun cancel() {
        synchronized(lock) {
            cancelLocked()
        }
    }

    private fun cancelLocked() {
        timerJob?.cancel()
        timerJob = null
        _remainingSeconds.value = null
        _stopAtEndOfTrack.value = false
    }

    fun close() {
        cancel()
        scope.cancel()
    }

    fun formatLabel(): String {
        val eot = _stopAtEndOfTrack.value
        val rem = _remainingSeconds.value
        return when {
            eot -> "End of track"
            rem != null -> "%d:%02d".format(rem / 60, rem % 60)
            else -> "Off"
        }
    }
}

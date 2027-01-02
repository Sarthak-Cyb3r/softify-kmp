package com.softify.playback

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Isolated Sleep Timer controller (`Off`, fixed minutes, or `End of track`).
 */
class SleepTimerController(
    private val onExpire: () -> Unit,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var timerJob: Job? = null

    private val _remainingSeconds = MutableStateFlow<Long?>(null)
    val remainingSeconds: StateFlow<Long?> = _remainingSeconds.asStateFlow()

    private val _stopAtEndOfTrack = MutableStateFlow(false)
    val stopAtEndOfTrack: StateFlow<Boolean> = _stopAtEndOfTrack.asStateFlow()

    fun setMinutes(minutes: Int) {
        cancel()
        if (minutes <= 0) return
        val endMs = System.currentTimeMillis() + minutes * 60_000L
        timerJob = scope.launch {
            while (true) {
                val leftSec = ((endMs - System.currentTimeMillis()) / 1_000L).coerceAtLeast(0L)
                _remainingSeconds.value = leftSec
                if (leftSec <= 0L) {
                    _remainingSeconds.value = null
                    onExpire()
                    break
                }
                delay(1_000L)
            }
        }
    }

    fun setEndOfTrack(enabled: Boolean) {
        cancel()
        _stopAtEndOfTrack.value = enabled
    }

    fun onTrackEnded(): Boolean {
        if (!_stopAtEndOfTrack.value) return false
        _stopAtEndOfTrack.value = false
        onExpire()
        return true
    }

    fun cancel() {
        timerJob?.cancel()
        timerJob = null
        _remainingSeconds.value = null
        _stopAtEndOfTrack.value = false
    }

    fun formatLabel(): String = when {
        _stopAtEndOfTrack.value -> "End of track"
        _remainingSeconds.value != null -> {
            val s = _remainingSeconds.value!!
            "%d:%02d".format(s / 60, s % 60)
        }
        else -> "Off"
    }
}

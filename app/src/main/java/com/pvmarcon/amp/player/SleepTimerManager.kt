package com.pvmarcon.amp.player

import com.pvmarcon.amp.domain.model.SleepTimerMode
import com.pvmarcon.amp.domain.model.SleepTimerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class SleepTimerManager(
    private val scope: CoroutineScope
) {
    private val _state = MutableStateFlow(SleepTimerState())
    val state: StateFlow<SleepTimerState> = _state.asStateFlow()

    private var timerJob: Job? = null

    fun start(mode: SleepTimerMode, onTimerExpired: () -> Unit) {
        timerJob?.cancel()
        timerJob = null

        when (mode) {
            SleepTimerMode.OFF -> {
                _state.value = SleepTimerState(mode = SleepTimerMode.OFF, remainingMs = null)
            }
            SleepTimerMode.END_OF_TRACK -> {
                _state.value = SleepTimerState(mode = SleepTimerMode.END_OF_TRACK, remainingMs = null)
            }
            SleepTimerMode.MINUTES_15,
            SleepTimerMode.MINUTES_30,
            SleepTimerMode.MINUTES_60 -> {
                val totalMs = durationMsFor(mode)
                _state.value = SleepTimerState(mode = mode, remainingMs = totalMs)
                timerJob = scope.launch {
                    var remaining = totalMs
                    while (remaining > 0L && isActive) {
                        delay(TICK_INTERVAL_MS)
                        remaining = (remaining - TICK_INTERVAL_MS).coerceAtLeast(0L)
                        if (remaining == 0L) {
                            _state.value = SleepTimerState(mode = SleepTimerMode.OFF, remainingMs = null)
                            timerJob = null
                            onTimerExpired()
                        } else {
                            _state.value = SleepTimerState(mode = mode, remainingMs = remaining)
                        }
                    }
                }
            }
        }
    }

    /**
     * Called when the current track finishes naturally.
     * Returns `true` if `END_OF_TRACK` mode was active (and resets state to `OFF`),
     * signaling the player controller to pause instead of advancing.
     */
    fun onTrackFinished(): Boolean {
        if (_state.value.mode == SleepTimerMode.END_OF_TRACK) {
            _state.value = SleepTimerState(mode = SleepTimerMode.OFF, remainingMs = null)
            return true
        }
        return false
    }

    fun cancel() {
        timerJob?.cancel()
        timerJob = null
        _state.value = SleepTimerState(mode = SleepTimerMode.OFF, remainingMs = null)
    }

    private fun durationMsFor(mode: SleepTimerMode): Long = when (mode) {
        SleepTimerMode.MINUTES_15 -> 15L * 60L * 1000L
        SleepTimerMode.MINUTES_30 -> 30L * 60L * 1000L
        SleepTimerMode.MINUTES_60 -> 60L * 60L * 1000L
        SleepTimerMode.OFF,
        SleepTimerMode.END_OF_TRACK -> 0L
    }

    private companion object {
        const val TICK_INTERVAL_MS = 1_000L
    }
}

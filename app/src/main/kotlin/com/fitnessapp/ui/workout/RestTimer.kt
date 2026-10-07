package com.fitnessapp.ui.workout

import android.content.Context
import android.os.VibrationEffect
import android.os.VibratorManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * App-wide rest timer, stored as an absolute end time so it survives screen changes.
 * Vibrates when it runs out while the app process is alive (a foreground notification comes later).
 */
@Singleton
class RestTimer @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    data class State(val endsAt: Long, val totalSeconds: Int)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow<State?>(null)
    val state: StateFlow<State?> = _state.asStateFlow()
    private var job: Job? = null

    fun start(seconds: Int) {
        _state.value = State(System.currentTimeMillis() + seconds * 1000L, seconds)
        schedule()
    }

    fun adjust(deltaSeconds: Int) {
        val current = _state.value ?: return
        val newEnd = current.endsAt + deltaSeconds * 1000L
        if (newEnd <= System.currentTimeMillis()) {
            cancel()
            return
        }
        _state.value = State(newEnd, (current.totalSeconds + deltaSeconds).coerceAtLeast(1))
        schedule()
    }

    fun cancel() {
        job?.cancel()
        _state.value = null
    }

    private fun schedule() {
        job?.cancel()
        val current = _state.value ?: return
        job = scope.launch {
            delay(current.endsAt - System.currentTimeMillis())
            _state.value = null
            vibrate()
        }
    }

    private fun vibrate() {
        val vibrator = context.getSystemService(VibratorManager::class.java)?.defaultVibrator ?: return
        vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 300, 150, 300), -1))
    }

    companion object {
        const val DEFAULT_REST_SECONDS = 120
    }
}

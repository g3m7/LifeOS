package com.personalos.app.ui

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay

enum class FocusTimerMode { COUNTDOWN, STOPWATCH }

/**
 * Focus timer state, owned by MainViewModel so it survives navigation between destinations
 * (previously it lived inside the screen and was reset every time you left the Focus tab).
 * Ticking uses the monotonic clock, so the countdown stays accurate even if frames are delayed.
 */
class FocusTimerState {
    var mode by mutableStateOf(FocusTimerMode.COUNTDOWN)
    var presetMinutes by mutableIntStateOf(25)
    var countdownRemainingSeconds by mutableIntStateOf(25 * 60)
    var stopwatchElapsedSeconds by mutableIntStateOf(0)
    var running by mutableStateOf(false)
    var label by mutableStateOf("")
    var selectedTaskId by mutableStateOf<String?>(null)

    /**
     * Call from a LaunchedEffect keyed on (running, mode). Returns when paused / finished.
     * [onCountdownFinished] receives the preset minutes of the finished session.
     */
    suspend fun runTicker(onCountdownFinished: (Int) -> Unit) {
        if (!running) return
        val startedAt = SystemClock.elapsedRealtime()
        if (mode == FocusTimerMode.COUNTDOWN) {
            val baseRemaining = countdownRemainingSeconds
            while (running) {
                delay(250L)
                val elapsed = ((SystemClock.elapsedRealtime() - startedAt) / 1000L).toInt()
                val left = (baseRemaining - elapsed).coerceAtLeast(0)
                if (left != countdownRemainingSeconds) countdownRemainingSeconds = left
                if (left == 0) {
                    running = false
                    val minutes = presetMinutes
                    onCountdownFinished(minutes)
                    countdownRemainingSeconds = presetMinutes * 60
                    return
                }
            }
        } else {
            val base = stopwatchElapsedSeconds
            while (running) {
                delay(250L)
                val elapsed = ((SystemClock.elapsedRealtime() - startedAt) / 1000L).toInt()
                if (base + elapsed != stopwatchElapsedSeconds) stopwatchElapsedSeconds = base + elapsed
            }
        }
    }
}

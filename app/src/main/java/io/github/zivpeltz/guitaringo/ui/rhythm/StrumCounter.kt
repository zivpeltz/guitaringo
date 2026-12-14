package io.github.zivpeltz.guitaringo.ui.rhythm

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.zivpeltz.guitaringo.audio.OnsetDetector
import io.github.zivpeltz.guitaringo.data.AppContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Counts strums through the microphone, e.g. during one-minute changes. */
class StrumCounter(private val container: AppContainer, private val scope: CoroutineScope) {
    var count by mutableIntStateOf(0)
        private set
    /** True once it has listened, so the count means something. */
    var used by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    private var job: Job? = null

    fun start() {
        if (job?.isActive == true) return
        count = 0
        used = true
        error = null
        job = scope.launch(Dispatchers.Default) {
            try {
                val input = container.audioInput()
                val detector = OnsetDetector(input.sampleRate)
                input.frames(OnsetDetector.FRAME, OnsetDetector.HOP).collect { if (detector.process(it) != null) count++ }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "Microphone unavailable"
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
    }
}

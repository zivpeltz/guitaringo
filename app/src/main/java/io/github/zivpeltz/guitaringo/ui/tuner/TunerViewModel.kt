package io.github.zivpeltz.guitaringo.ui.tuner

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.zivpeltz.guitaringo.audio.PitchReader
import io.github.zivpeltz.guitaringo.data.AppContainer
import io.github.zivpeltz.guitaringo.domain.Tuning
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

data class TunerState(
    val listening: Boolean = false,
    val reading: Tuning.Reading? = null,
    /** Strings (by number) that have been held in tune long enough to tick off. */
    val tunedStrings: Set<Int> = emptySet(),
    val error: String? = null,
)

class TunerViewModel(private val container: AppContainer) : ViewModel() {
    var state by mutableStateOf(TunerState())
        private set
    private var job: Job? = null
    private val inTuneMs = mutableMapOf<Int, Long>()

    fun start() {
        if (job?.isActive == true) return
        val input = container.audioInput()
        val reader = PitchReader(input.sampleRate)
        val frameMs = HOP * 1000L / input.sampleRate
        state = state.copy(listening = true, error = null)
        job = viewModelScope.launch {
            input.frames(FRAME, HOP)
                .map { frame -> reader.read(frame)?.let(Tuning::read) }
                .flowOn(Dispatchers.Default)
                .catch { state = state.copy(listening = false, error = it.message ?: "Microphone unavailable") }
                .collect { reading ->
                    var tuned = state.tunedStrings
                    if (reading != null && reading.inTune) {
                        val held = (inTuneMs[reading.string.number] ?: 0) + frameMs
                        inTuneMs[reading.string.number] = held
                        if (held >= HOLD_MS) tuned = tuned + reading.string.number
                    }
                    state = state.copy(reading = reading, tunedStrings = tuned)
                }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        state = state.copy(listening = false, reading = null)
    }

    fun resetStrings() {
        inTuneMs.clear()
        state = state.copy(tunedStrings = emptySet())
    }

    companion object {
        const val FRAME = PitchReader.FRAME
        const val HOP = PitchReader.HOP
        /** How long a string must stay in tune to be ticked off. */
        const val HOLD_MS = 700L
    }
}

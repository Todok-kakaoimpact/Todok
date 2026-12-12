package com.todok.app.core.audio

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

/** 파장 한 칸이 담는 시간(ms). 녹음하는 속도에 맞춰 이만큼마다 한 칸씩 늘어난다. */
const val WAVE_STEP_MS = 120L

data class RecState(
    val recording: Boolean = false,
    val elapsedMs: Long = 0,
    /** 최근 파장 값(0f..1f). 기준선 · 점수 없음 */
    val amplitudes: List<Float> = emptyList(),
    /** 녹음 시작부터 [WAVE_STEP_MS] 마다 끝난 칸의 가장 큰 소리(0f..1f). 끝난 칸만 들어 있다. */
    val history: List<Float> = emptyList(),
)

data class RecResult(
    val file: File?,
    val durationSec: Int,
    val hitLimit: Boolean,
    /** 녹음 전체의 파장(칸마다 가장 큰 소리). 우표 고르기 화면의 내 목소리 막대가 이 모양을 그대로 쓴다. */
    val waveform: List<Float> = emptyList(),
)

/** 파장을 글자 한 개씩(0..9)으로 줄여 화면 사이로 넘긴다. 길이는 칸 수와 같다. */
fun List<Float>.encodeWave(): String = joinToString("") { ((it.coerceIn(0f, 1f) * 9f) + 0.5f).toInt().toString() }

fun decodeWave(s: String): List<Float> = s.mapNotNull { c -> c.digitToIntOrNull()?.let { it / 9f } }

/** 낭독 녹음(HM-11)과 편지 녹음(LT-21)이 함께 쓰는 녹음 진행 로직 */
class RecordingSession(
    private val scope: CoroutineScope,
    private val recorder: AudioRecorder,
    private val limitSec: () -> Int,
    private val onFinished: (RecResult) -> Unit,
) {
    private val _state = MutableStateFlow(RecState())
    val state: StateFlow<RecState> = _state.asStateFlow()
    private var job: Job? = null
    private val history = ArrayList<Float>()
    private var windowMax = 0f

    /** 녹음 시작. 마이크를 열 수 없으면 false */
    fun start(): Boolean {
        if (recorder.isRecording) return true
        try { recorder.start() } catch (_: Exception) { recorder.release(); return false }
        val startedAt = System.currentTimeMillis()
        history.clear(); windowMax = 0f
        _state.value = RecState(recording = true)
        job = scope.launch {
            while (isActive) {
                delay(50)
                val elapsed = System.currentTimeMillis() - startedAt
                val level = recorder.amplitude()
                windowMax = maxOf(windowMax, level)
                // 한 칸(WAVE_STEP_MS)이 끝날 때마다 그 칸의 가장 큰 소리를 기록으로 남기고 새 칸을 시작한다
                val done = (elapsed / WAVE_STEP_MS).toInt()
                while (history.size < done) { history.add(windowMax); windowMax = level }
                _state.value = RecState(true, elapsed, (_state.value.amplitudes + level).takeLast(60), history.toList())
                if (elapsed >= limitSec() * 1000L) { finish(hitLimit = true); break }
            }
        }
        return true
    }

    fun stop() = finish(hitLimit = false)

    fun release() {
        job?.cancel()
        recorder.release()
    }

    private fun finish(hitLimit: Boolean) {
        if (!recorder.isRecording) return
        job?.cancel()
        val r = recorder.stop()
        _state.value = RecState()
        onFinished(RecResult(r?.first, r?.second ?: 0, hitLimit, history + windowMax))
    }
}

package com.todok.app.core.audio

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject

/**
 * MediaRecorder 기반 녹음기 (AAC · 모노 · 44.1kHz · 64kbps, 기술 스택 문서 1-2).
 * 파장은 [maxAmplitude] 를 약 50ms 마다 읽어 0f..1f 로 바꿔 쓴다.
 * 화면(ViewModel)마다 새로 만들어 쓰므로 Singleton 이 아니다.
 */
class AudioRecorder @Inject constructor(@ApplicationContext private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var file: File? = null
    private var startedAt = 0L

    val isRecording: Boolean get() = recorder != null

    fun start(): File {
        stopQuietly()
        val dir = File(context.filesDir, "recordings").apply { mkdirs() } // 앱 전용 저장 공간
        val out = File(dir, "rec_${System.currentTimeMillis()}.m4a")
        val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else @Suppress("DEPRECATION") MediaRecorder()
        r.setAudioSource(MediaRecorder.AudioSource.MIC)
        r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        r.setAudioChannels(1)
        r.setAudioSamplingRate(44_100)
        r.setAudioEncodingBitRate(64_000)
        r.setOutputFile(out.absolutePath)
        r.prepare()
        r.start()
        recorder = r
        file = out
        startedAt = System.currentTimeMillis()
        return out
    }

    /** 현재 소리 크기 0f..1f */
    fun amplitude(): Float {
        val max = try { recorder?.maxAmplitude ?: 0 } catch (_: Exception) { 0 }
        return (max / 12_000f).coerceIn(0f, 1f)
    }

    /** 녹음을 멈추고 (파일, 길이(초)) 를 돌려준다. 너무 짧으면 null. */
    fun stop(): Pair<File, Int>? {
        val r = recorder ?: return null
        val f = file
        val elapsed = System.currentTimeMillis() - startedAt
        recorder = null
        val ok = try { r.stop(); true } catch (_: RuntimeException) { false }
        r.release()
        if (!ok || f == null || elapsed < 800) { f?.delete(); return null }
        return f to ((elapsed + 500) / 1000).toInt().coerceAtLeast(1)
    }

    fun release() = stopQuietly()

    private fun stopQuietly() {
        recorder?.let { runCatching { it.stop() }; it.release() }
        recorder = null
    }
}

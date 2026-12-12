package com.todok.app.core.audio

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File
import javax.inject.Inject

data class PlaybackState(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val speed: Float = 1f,
    val ended: Boolean = false,
    val failed: Boolean = false,
)

/**
 * Media3 ExoPlayer 래퍼 (스트리밍 재생 · 속도 조절).
 * 다른 사람 목소리는 기기에 저장하지 않는다(PRD): ExoPlayer 기본값은 디스크 캐시를 쓰지 않으므로
 * CacheDataSource 를 붙이지 않는다. 화면(ViewModel)마다 새로 만들어 쓰고 onCleared 에서 [release].
 *
 * 재생 위치는 UI 가 [refreshPosition] 을 주기적으로 불러 갱신한다.
 */
class AudioPlayer @Inject constructor(@ApplicationContext private val context: Context) {

    private var player: ExoPlayer? = null
    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    private fun ensure(): ExoPlayer = player ?: ExoPlayer.Builder(context).build().also { p ->
        p.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) = _state.update { it.copy(isPlaying = isPlaying) }
            override fun onPlaybackStateChanged(playbackState: Int) = _state.update {
                it.copy(
                    isBuffering = playbackState == Player.STATE_BUFFERING,
                    ended = playbackState == Player.STATE_ENDED,
                    durationMs = p.duration.coerceAtLeast(0),
                )
            }
            override fun onPlayerError(error: PlaybackException) = _state.update { it.copy(failed = true, isPlaying = false) }
        })
        player = p
    }

    /** 서명 URL(스트리밍) 또는 로컬 파일 재생 */
    fun playUrl(url: String, autoPlay: Boolean = true) = prepare(Uri.parse(url), autoPlay)
    fun playFile(file: File) = prepare(Uri.fromFile(file), true)

    private fun prepare(uri: Uri, autoPlay: Boolean) {
        val p = ensure()
        _state.update { PlaybackState(speed = it.speed) }
        p.setMediaItem(MediaItem.fromUri(uri))
        p.playbackParameters = PlaybackParameters(_state.value.speed)
        p.prepare()
        if (autoPlay) p.play() else p.pause()
    }

    fun toggle() {
        val p = player ?: return
        if (p.playbackState == Player.STATE_ENDED) { p.seekTo(0); p.play() }
        else if (p.isPlaying) p.pause() else p.play()
    }

    fun pause() { player?.pause() }
    fun seekTo(ms: Long) { player?.seekTo(ms); refreshPosition() }

    fun setSpeed(speed: Float) {
        player?.playbackParameters = PlaybackParameters(speed)
        _state.update { it.copy(speed = speed) }
    }

    fun refreshPosition() {
        val p = player ?: return
        _state.update { it.copy(positionMs = p.currentPosition.coerceAtLeast(0), durationMs = p.duration.coerceAtLeast(0)) }
    }

    fun release() {
        player?.release()
        player = null
        _state.value = PlaybackState()
    }
}

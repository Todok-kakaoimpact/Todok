package com.todok.app.core.ui

import androidx.lifecycle.viewModelScope
import com.todok.app.core.audio.AudioPlayer
import com.todok.app.core.audio.PlaybackState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** 재생 화면(청취 · 받은 편지 · 내 낭독 상세)이 공유하는 ViewModel 부모 */
abstract class PlaybackViewModel(protected val player: AudioPlayer) : BaseViewModel() {
    val playback: StateFlow<PlaybackState> = player.state

    init {
        viewModelScope.launch {
            while (isActive) { delay(100); player.refreshPosition() }
        }
    }

    fun togglePlay() = player.toggle()
    fun seekTo(ms: Long) = player.seekTo(ms)
    fun setSpeed(speed: Float) = player.setSpeed(speed)
    fun pausePlayback() = player.pause()

    override fun onCleared() {
        player.release()
        super.onCleared()
    }
}

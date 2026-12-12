package com.todok.app.feature.home

import com.todok.app.core.designsystem.TodokToastHost
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.todok.app.core.audio.AudioPlayer
import com.todok.app.core.designsystem.*
import com.todok.app.core.ui.*
import com.todok.app.data.local.CandidateStore
import com.todok.app.data.local.RecordingCandidate
import com.todok.app.feature.common.CompletionScreen
import com.todok.app.domain.repository.ReadingRepository
import com.todok.app.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import java.io.File
import javax.inject.Inject

@HiltViewModel
class CandidatesViewModel @Inject constructor(
    handle: SavedStateHandle,
    private val store: CandidateStore,
    private val readings: ReadingRepository,
    player: AudioPlayer,
) : PlaybackViewModel(player) {
    private val passageId = handle.toRoute<Routes.Candidates>().passageId

    /** 오래된 순으로 "녹음 1, 2, 3" 번호를 붙여 보여준다 */
    val candidates: StateFlow<List<RecordingCandidate>> = store.all
        .map { list -> list.filter { it.passageId == passageId }.sortedBy { it.createdAt } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), store.forPassage(passageId).sortedBy { it.createdAt })

    private val _selectedId = MutableStateFlow<String?>(candidates.value.lastOrNull()?.id)
    val selectedId: StateFlow<String?> = _selectedId.asStateFlow()
    private val _playingId = MutableStateFlow<String?>(null)
    val playingId: StateFlow<String?> = _playingId.asStateFlow()
    private val _uploading = MutableStateFlow(false)
    val uploading: StateFlow<Boolean> = _uploading.asStateFlow()
    private val _uploaded = Channel<Unit>(Channel.BUFFERED)
    val uploaded = _uploaded.receiveAsFlow()

    fun select(id: String) { _selectedId.value = id }

    fun play(c: RecordingCandidate) {
        if (_playingId.value == c.id) togglePlay()
        else { _playingId.value = c.id; player.playFile(File(c.path)) }
    }

    fun toggleStar(id: String) = store.toggleStar(id)

    fun upload() {
        val c = candidates.value.firstOrNull { it.id == (_selectedId.value ?: return) } ?: return
        if (_uploading.value) return
        pausePlayback()
        _uploading.value = true
        launchCatching(onError = { _uploading.value = false; toast(it.userMessage()) }) {
            readings.upload(passageId, File(c.path), c.durationSec) // 업로드한 1개만 서버로 간다
            store.clearPassage(passageId)                            // 나머지 후보는 자동 정리
            _uploading.value = false
            _uploaded.trySend(Unit)
        }
    }
}

/** HM-12 녹음 후보 · 업로드 */
@Composable
fun CandidatesScreen(onBack: () -> Unit, onRerecord: () -> Unit, onUploaded: () -> Unit, vm: CandidatesViewModel = hiltViewModel()) {
    val list by vm.candidates.collectAsStateWithLifecycle()
    val selected by vm.selectedId.collectAsStateWithLifecycle()
    val playingId by vm.playingId.collectAsStateWithLifecycle()
    val playback by vm.playback.collectAsStateWithLifecycle()
    val uploading by vm.uploading.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    CollectMessages(vm.messages, snackbar)
    LaunchedEffect(Unit) { vm.uploaded.collect { onUploaded() } }

    Box(Modifier.fillMaxSize()) {
        CandidatesContent(
            list = list, selectedId = selected, playingId = playingId, playback = playback, uploading = uploading,
            onBack = onBack, onSelect = vm::select, onPlay = vm::play, onStar = vm::toggleStar,
            onRerecord = onRerecord, onUpload = vm::upload,
        )
        // 아래 두 버튼과 시스템 내비게이션 바에 가려지지 않도록 위쪽에 띄운다
        TodokToastHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 210.dp))
    }
}

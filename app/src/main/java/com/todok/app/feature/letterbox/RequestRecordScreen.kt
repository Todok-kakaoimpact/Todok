package com.todok.app.feature.letterbox

import com.todok.app.core.designsystem.TodokToastHost
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.todok.app.R
import com.todok.app.core.audio.AudioPlayer
import com.todok.app.core.audio.AudioRecorder
import com.todok.app.core.audio.RecState
import com.todok.app.core.audio.RecordingSession
import com.todok.app.core.designsystem.ConfirmDialog
import com.todok.app.core.designsystem.ErrorBox
import com.todok.app.core.designsystem.LoadingBox
import com.todok.app.core.designsystem.NavBarScrim
import com.todok.app.core.designsystem.StatusBarIcons
import com.todok.app.core.designsystem.TodokColors
import com.todok.app.core.designsystem.TodokText
import com.todok.app.core.ui.CollectMessages
import com.todok.app.core.ui.Load
import com.todok.app.core.ui.PlaybackViewModel
import com.todok.app.core.ui.SecureScreen
import com.todok.app.core.ui.formatDuration
import com.todok.app.core.ui.formatMs
import com.todok.app.core.ui.loadCatching
import com.todok.app.domain.model.ErrorCode
import com.todok.app.domain.model.LetterRequest
import com.todok.app.domain.model.ServiceConfig
import com.todok.app.domain.model.TodokException
import com.todok.app.domain.model.errorMessage
import com.todok.app.domain.repository.LetterRepository
import com.todok.app.domain.repository.UserRepository
import com.todok.app.core.audio.encodeWave
import com.todok.app.feature.home.PaceWaveform
import com.todok.app.feature.home.Prompter
import com.todok.app.feature.home.RecordControl
import com.todok.app.feature.home.TitleBar
import com.todok.app.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

sealed interface LetterRecordPhase {
    data object Ready : LetterRecordPhase
    data object Recording : LetterRecordPhase
    data class Recorded(val file: File, val durationSec: Int, val waveform: List<Float> = emptyList()) : LetterRecordPhase
}

@HiltViewModel
class RequestRecordViewModel @Inject constructor(
    handle: SavedStateHandle,
    private val letters: LetterRepository,
    private val users: UserRepository,
    recorder: AudioRecorder,
    player: AudioPlayer,
) : PlaybackViewModel(player) {
    val requestId = handle.toRoute<Routes.RequestRecord>().requestId

    private val _request = MutableStateFlow<Load<LetterRequest>>(Load.Loading)
    val request: StateFlow<Load<LetterRequest>> = _request.asStateFlow()
    private val _lettersLeft = MutableStateFlow<Int?>(null)
    val lettersLeft: StateFlow<Int?> = _lettersLeft.asStateFlow()
    private val _phase = MutableStateFlow<LetterRecordPhase>(LetterRecordPhase.Ready)
    val phase: StateFlow<LetterRecordPhase> = _phase.asStateFlow()
    /** 녹음이 끝나면 곧바로 우표 고르기(W3)로 넘어가도록 알린다 */
    private val _recorded = Channel<LetterRecordPhase.Recorded>(Channel.BUFFERED)
    val recorded = _recorded.receiveAsFlow()
    private var handedOver = false

    private val session = RecordingSession(
        scope = viewModelScope, recorder = recorder, limitSec = { ServiceConfig.LETTER_LIMIT_SEC },
        onFinished = { r ->
            val f = r.file
            if (f == null) { _phase.value = LetterRecordPhase.Ready; toast("너무 짧아서 저장되지 않았어요") }
            else {
                val done = LetterRecordPhase.Recorded(f, r.durationSec, r.waveform)
                _phase.value = done
                if (r.hitLimit) toast("조금만 더 짧게 읽어볼까요?")
                _recorded.trySend(done)
            }
        },
    )
    val rec = session.state

    init { load() }

    fun load() {
        _request.value = Load.Loading
        viewModelScope.launch {
            _request.value = loadCatching { letters.request(requestId) }
            runCatching { _lettersLeft.value = users.me().quota.letterLeft }
        }
    }

    fun start() {
        if (_lettersLeft.value == 0) { toast(TodokException(ErrorCode.LETTER_DAILY_LIMIT).errorMessage()); return }
        discardRecording()
        handedOver = false
        if (session.start()) _phase.value = LetterRecordPhase.Recording else toast("마이크를 사용할 수 없어요")
    }

    fun stop() = session.stop()

    fun discardRecording() {
        (_phase.value as? LetterRecordPhase.Recorded)?.file?.delete()
        pausePlayback()
        _phase.value = LetterRecordPhase.Ready
    }

    /** 우표 고르기로 넘길 때: 파일 소유권이 다음 화면으로 넘어간다 */
    fun handOver() { handedOver = true }

    override fun onCleared() {
        session.release()
        if (!handedOver) (_phase.value as? LetterRecordPhase.Recorded)?.file?.delete()
        super.onCleared()
    }
}

/** W2 편지 녹음 (연결 화면): 녹음이 끝나면 곧바로 우표 고르기(W3)로 넘어간다. 다시 녹음하려면 W3 에서 뒤로 온다. */
@Composable
fun RequestRecordScreen(onBack: () -> Unit, onNext: (requestId: String, path: String, durationSec: Int, wave: String) -> Unit, vm: RequestRecordViewModel = hiltViewModel()) {
    SecureScreen()
    val context = LocalContext.current
    val request by vm.request.collectAsStateWithLifecycle()
    val rec by vm.rec.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    CollectMessages(vm.messages, snackbar)
    var showPermissionHelp by remember { mutableStateOf(false) }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.start() else showPermissionHelp = true
    }
    fun onStart() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) vm.start()
        else permission.launch(Manifest.permission.RECORD_AUDIO)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { if (rec.recording) vm.stop() }
    LaunchedEffect(Unit) {
        vm.recorded.collect { p -> vm.pausePlayback(); vm.handOver(); onNext(vm.requestId, p.file.absolutePath, p.durationSec, p.waveform.encodeWave()) }
    }

    Box(Modifier.fillMaxSize()) {
        LetterRecordContent(
            request = request, rec = rec, onBack = onBack,
            onToggle = { if (rec.recording) vm.stop() else onStart() }, onRetry = vm::load,
        )
        TodokToastHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 120.dp))
    }

    if (showPermissionHelp) ConfirmDialog(
        "녹음하려면 마이크 권한이 필요해요", "설정 열기", "닫기",
        onConfirm = {
            showPermissionHelp = false
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
        },
        onDismiss = { showPermissionHelp = false },
    )
}

/**
 * W2 편지 녹음(파장). 낭독 녹음(R3)과 같은 틀이다: 뒤로가기 · 프롬프터 카드(읽을 문구) · 파장 · 시간 · 안내 문구 · 녹음 버튼.
 * 568 폭 프레임 값을 1.379 로 나눠 412 폭 기준으로 옮겼다. 배경은 낭독 녹음과 같은 그림.
 */
@Composable
fun LetterRecordContent(
    request: Load<LetterRequest>,
    rec: RecState,
    onBack: () -> Unit,
    onToggle: () -> Unit,
    onRetry: () -> Unit,
) {
    StatusBarIcons(light = false)
    val topInset = maxOf(44.dp, WindowInsets.statusBars.asPaddingValues().calculateTopPadding())
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Box(Modifier.fillMaxSize().background(Color.White)) {
        Image(painterResource(R.drawable.bg_record), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Column(Modifier.fillMaxSize().padding(top = topInset, bottom = navInset)) {
            TitleBar("", onBack)
            when (request) {
                Load.Loading -> LoadingBox()
                is Load.Error -> ErrorBox(request.message, onRetry)
                is Load.Success -> BoxWithConstraints(Modifier.fillMaxSize()) {
                    // 화면이 낮으면 카드를 줄여서 아래 버튼이 밀려나지 않게 한다
                    val cardHeight = minOf(432.dp, maxHeight - 290.dp)
                    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
                        Prompter(request.data.body, Modifier.height(cardHeight)) // 요청한 사람이 읽어 달라고 적은 문구(제목 제외)
                        Spacer(Modifier.height(15.dp))
                        Column(Modifier.align(Alignment.CenterHorizontally).widthIn(max = 346.dp).fillMaxWidth()) {
                            PaceWaveform(rec) // 녹음하는 속도에 맞춰 막대가 생기고 흘러간다
                            Spacer(Modifier.height(2.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(formatMs(rec.elapsedMs), style = TodokText.TagSmall, color = TodokColors.G4)
                                Text("최대 ${formatDuration(ServiceConfig.LETTER_LIMIT_SEC)}", style = TodokText.TagSmall, color = TodokColors.G4)
                            }
                        }
                        RecordControl(rec.recording, onToggle, Modifier.weight(1f).fillMaxWidth())
                    }
                }
            }
        }
        NavBarScrim() // 피그마 Navigation bar 의 회색 그라데이션
    }
}

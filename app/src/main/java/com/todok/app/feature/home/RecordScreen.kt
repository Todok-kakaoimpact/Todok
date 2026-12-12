package com.todok.app.feature.home

import com.todok.app.core.designsystem.TodokToastHost
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.todok.app.core.audio.AudioRecorder
import com.todok.app.core.audio.RecordingSession
import com.todok.app.core.designsystem.*
import com.todok.app.core.ui.*
import com.todok.app.data.local.CandidateStore
import com.todok.app.data.local.RecordCheck
import com.todok.app.domain.model.Passage
import com.todok.app.domain.model.ServiceConfig
import com.todok.app.domain.repository.PassageRepository
import com.todok.app.domain.repository.UserRepository
import com.todok.app.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class RecordDialog { REPLACE_OLDEST, ALL_STARRED }

@HiltViewModel
class RecordViewModel @Inject constructor(
    handle: SavedStateHandle,
    private val passages: PassageRepository,
    private val users: UserRepository,
    private val store: CandidateStore,
    recorder: AudioRecorder,
) : BaseViewModel() {
    private val passageId = handle.toRoute<Routes.Record>().passageId

    private val _passage = MutableStateFlow<Load<Passage>>(Load.Loading)
    val passage: StateFlow<Load<Passage>> = _passage.asStateFlow()
    private val _uploadLeft = MutableStateFlow<Int?>(null)
    val uploadLeft: StateFlow<Int?> = _uploadLeft.asStateFlow()
    private val _dialog = MutableStateFlow<RecordDialog?>(null)
    val dialog: StateFlow<RecordDialog?> = _dialog.asStateFlow()

    /** 이 글로 보관 중인 녹음 후보 수. 0 이면 녹음 목록 버튼을 숨긴다. */
    val candidateCount: StateFlow<Int> = store.all
        .map { list -> list.count { it.passageId == passageId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), store.forPassage(passageId).size)

    /** 녹음이 끝나 후보로 저장됨. 값 = 제한 시간에 걸려 자동으로 멈췄는지 */
    private val _finished = Channel<Boolean>(Channel.BUFFERED)
    val finished = _finished.receiveAsFlow()

    private val session = RecordingSession(
        scope = viewModelScope, recorder = recorder,
        limitSec = { (passage.value as? Load.Success)?.data?.limitSec ?: 180 },
        onFinished = { r ->
            val file = r.file
            if (file == null) toast("너무 짧아서 저장되지 않았어요")
            else { store.add(passageId, file, r.durationSec); _finished.trySend(r.hitLimit) }
        },
    )
    val rec = session.state

    init { load() }

    fun load() {
        _passage.value = Load.Loading
        viewModelScope.launch {
            _passage.value = loadCatching { passages.passage(passageId) }
            runCatching { _uploadLeft.value = users.me().quota.uploadLeft }
        }
    }

    /** 마이크 권한이 있을 때 호출. 후보 3칸 규칙을 먼저 확인한다(H-07) */
    fun requestStart() {
        when (store.check(passageId, ServiceConfig.CANDIDATE_MAX)) {
            RecordCheck.OK -> begin()
            RecordCheck.NEEDS_REPLACE -> _dialog.value = RecordDialog.REPLACE_OLDEST
            RecordCheck.ALL_STARRED -> _dialog.value = RecordDialog.ALL_STARRED
        }
    }

    fun confirmReplace() { store.removeOldestUnstarred(passageId); _dialog.value = null; begin() }
    fun dismissDialog() { _dialog.value = null }
    fun stop() = session.stop()

    private fun begin() { if (!session.start()) toast("마이크를 사용할 수 없어요. 잠시 뒤에 다시 시도해 주세요") }

    override fun onCleared() { session.release(); super.onCleared() }
}

/** HM-11 녹음용 문장 화면 */
@Composable
fun RecordScreen(onBack: () -> Unit, onRecorded: () -> Unit, onOpenCandidates: () -> Unit, vm: RecordViewModel = hiltViewModel()) {
    SecureScreen()
    val context = LocalContext.current
    val passage by vm.passage.collectAsStateWithLifecycle()
    val rec by vm.rec.collectAsStateWithLifecycle()
    val dialog by vm.dialog.collectAsStateWithLifecycle()
    val candidateCount by vm.candidateCount.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    CollectMessages(vm.messages, snackbar)

    var showPermissionHelp by remember { mutableStateOf(false) }
    var showLimit by remember { mutableStateOf(false) }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.requestStart() else showPermissionHelp = true
    }
    fun onRecordClick() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) vm.requestStart()
        else permission.launch(Manifest.permission.RECORD_AUDIO) // 처음 녹음 버튼을 누를 때 요청
    }

    LaunchedEffect(Unit) { vm.finished.collect { hitLimit -> if (hitLimit) showLimit = true else onRecorded() } }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { if (rec.recording) vm.stop() } // 전화 · 앱 이탈 시 자동 멈춤

    Box(Modifier.fillMaxSize()) {
        RecordContent(
            state = passage, rec = rec,
            onBack = onBack,
            onToggle = { if (rec.recording) vm.stop() else onRecordClick() },
            candidateCount = candidateCount,
            onOpenCandidates = onOpenCandidates,
            onRetry = vm::load,
        )
        // 하단 시스템 내비게이션 바와 녹음 버튼 영역에 가려지지 않도록 위쪽(화면 아래에서 240)에 띄운다
        TodokToastHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 240.dp))
    }

    when (dialog) {
        RecordDialog.REPLACE_OLDEST -> ConfirmDialog("가장 오래된 녹음이 지워져요. 새로 녹음할까요?", "새로 녹음", onConfirm = vm::confirmReplace, onDismiss = vm::dismissDialog)
        RecordDialog.ALL_STARRED -> ConfirmDialog(
            "별표를 하나 풀어야 새로 녹음할 수 있어요.\n녹음 목록에서 풀어 주세요.", "녹음 목록 보기", "닫기",
            onConfirm = { vm.dismissDialog(); onOpenCandidates() },
            onDismiss = vm::dismissDialog,
        )
        null -> {}
    }
    if (showLimit) ConfirmDialog("조금만 더 짧게 읽어볼까요?", "확인", dismissText = null, onConfirm = { showLimit = false; onRecorded() }, onDismiss = { showLimit = false; onRecorded() })
    if (showPermissionHelp) ConfirmDialog(
        "녹음하려면 마이크 권한이 필요해요", "설정 열기", "닫기",
        onConfirm = {
            showPermissionHelp = false
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
        },
        onDismiss = { showPermissionHelp = false },
    )
}

@Composable
fun RecordButton(recording: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.size(76.dp).clip(CircleShape).background(TodokColors.Orange)
            .clickable(role = Role.Button, onClickLabel = if (recording) "녹음 멈추기" else "녹음 시작", onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(if (recording) Icons.Filled.Stop else Icons.Filled.Mic, contentDescription = null, tint = Color.White, modifier = Modifier.size(36.dp))
    }
}

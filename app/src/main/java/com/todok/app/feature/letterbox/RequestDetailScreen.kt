package com.todok.app.feature.letterbox

import com.todok.app.core.designsystem.TodokToastHost
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.todok.app.R
import com.todok.app.core.designsystem.ErrorBox
import com.todok.app.core.designsystem.LoadingBox
import com.todok.app.core.designsystem.NavBarScrim
import com.todok.app.core.designsystem.StatusBarIcons
import com.todok.app.core.designsystem.TodokColors
import com.todok.app.core.designsystem.TodokText
import com.todok.app.core.ui.BaseViewModel
import com.todok.app.core.ui.CollectMessages
import com.todok.app.core.ui.Load
import com.todok.app.core.ui.agoText
import com.todok.app.core.ui.loadCatching
import com.todok.app.core.ui.remainingDetailText
import com.todok.app.domain.model.ErrorCode
import com.todok.app.domain.model.LetterRequest
import com.todok.app.domain.model.ReactionType
import com.todok.app.domain.model.ReportReason
import com.todok.app.domain.model.ReportTarget
import com.todok.app.domain.model.TodokException
import com.todok.app.domain.model.errorMessage
import com.todok.app.domain.repository.CommonRepository
import com.todok.app.domain.repository.LetterRepository
import com.todok.app.domain.repository.UserRepository
import com.todok.app.feature.home.ListenReportSheet
import com.todok.app.feature.home.TitleBar
import com.todok.app.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class RequestDetailViewModel @Inject constructor(
    handle: SavedStateHandle,
    private val letters: LetterRepository,
    private val users: UserRepository,
    private val common: CommonRepository,
) : BaseViewModel() {
    val requestId = handle.toRoute<Routes.RequestDetail>().requestId

    private val _request = MutableStateFlow<Load<LetterRequest>>(Load.Loading)
    val request: StateFlow<Load<LetterRequest>> = _request.asStateFlow()
    private val _lettersLeft = MutableStateFlow<Int?>(null)
    /** 오늘 더 보낼 수 있는 편지 수 ("남은 편지 10통") */
    val lettersLeft: StateFlow<Int?> = _lettersLeft.asStateFlow()
    private val _sanctionedUntil = MutableStateFlow<java.time.Instant?>(null)
    /** 업로드 제재가 끝나는 때(제재 중이 아니면 null) */
    val sanctionedUntil: StateFlow<java.time.Instant?> = _sanctionedUntil.asStateFlow()
    private val _reasons = MutableStateFlow<List<ReportReason>>(emptyList())
    val reasons: StateFlow<List<ReportReason>> = _reasons.asStateFlow()
    private val _closed = Channel<Unit>(Channel.BUFFERED)
    val closed = _closed.receiveAsFlow()

    init { load() }

    fun load() {
        _request.value = Load.Loading
        viewModelScope.launch {
            _request.value = loadCatching { letters.request(requestId) }
            runCatching {
                val me = users.me()
                _lettersLeft.value = me.quota.letterLeft
                _sanctionedUntil.value = me.sanctionedUntil?.takeIf { it.isAfter(java.time.Instant.now()) }
            }
            runCatching { _reasons.value = common.reportReasons() }
        }
    }

    /** 오늘 보낼 수 있는 편지를 다 보냈으면 녹음 화면으로 넘어가지 않고 안내한다. 넘어가도 되면 true. */
    fun canStart(): Boolean {
        if (_lettersLeft.value == 0) { toast(TodokException(ErrorCode.LETTER_DAILY_LIMIT).errorMessage()); return false }
        return true
    }

    fun report(reason: ReportReason, detail: String?) = launchCatching {
        common.report(ReportTarget.REQUEST, requestId, reason.code, detail)
        toast("신고가 접수됐어요")
        _closed.trySend(Unit)
    }
}

/** W1 요청 상세 (연결 화면): 상태는 ViewModel, 그리는 일은 [RequestDetailContent] */
@Composable
fun RequestDetailScreen(onBack: () -> Unit, onStart: (String) -> Unit, vm: RequestDetailViewModel = hiltViewModel()) {
    val request by vm.request.collectAsStateWithLifecycle()
    val left by vm.lettersLeft.collectAsStateWithLifecycle()
    val sanctionedUntil by vm.sanctionedUntil.collectAsStateWithLifecycle()
    val reasons by vm.reasons.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    CollectMessages(vm.messages, snackbar)
    LaunchedEffect(Unit) { vm.closed.collect { onBack() } }
    var showReport by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        RequestDetailContent(
            request = request, lettersLeft = left, sanctionedUntil = sanctionedUntil, onBack = onBack,
            onReport = { showReport = true },
            onStart = { if (vm.canStart()) onStart(vm.requestId) },
            onRetry = vm::load,
        )
        TodokToastHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 120.dp))
    }
    if (showReport) ListenReportSheet(reasons, onSubmit = { reason, note -> showReport = false; vm.report(reason, note) }, onDismiss = { showReport = false })
}

/**
 * W1 요청 상세. 568 폭 프레임 값을 1.379 로 나눠 412 폭 기준으로 옮겼고, 화면 높이 비율(955 기준)로 같이 키우고 줄인다.
 * 위에서부터: 뒤로가기(y=44) · 편지 카드(y=159: 요청한 사람 · 줄 노트 요청 문구 · 신고 / 남은 시간) ·
 * 안내 한 줄(y=794) · [읽어보기](y=825). 배경은 분홍빛 그림.
 */
@Composable
fun RequestDetailContent(
    request: Load<LetterRequest>,
    lettersLeft: Int?,
    sanctionedUntil: java.time.Instant? = null,
    onBack: () -> Unit,
    onReport: () -> Unit,
    onStart: () -> Unit,
    onRetry: () -> Unit,
) {
    StatusBarIcons(light = false)
    val topInset = maxOf(44.dp, WindowInsets.statusBars.asPaddingValues().calculateTopPadding())
    BoxWithConstraints(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.White)) {
        Image(painterResource(R.drawable.bg_request_detail), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        val k = maxHeight.value / 955f
        val base = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(base.density * k, base.fontScale)) {
            Box(Modifier.fillMaxSize()) {
                when (request) {
                    Load.Loading -> Box(Modifier.fillMaxSize().padding(top = 92.dp)) { LoadingBox() }
                    is Load.Error -> Box(Modifier.fillMaxSize().padding(top = 92.dp)) { ErrorBox(request.message, onRetry) }
                    is Load.Success -> {
                        val r = request.data
                        Box(Modifier.align(Alignment.TopCenter).offset(y = 159.dp).width(324.dp)) {
                            NoteSheet(
                                avatar = R.drawable.avatar_requester, name = r.requesterNickname, nameSuffix = " 님의 요청", sub = r.postedAt.agoText(),
                                title = r.title, body = r.body, chip = r.closesAt.remainingDetailText(), onReport = onReport,
                            )
                        }
                        // 남은 편지 수는 알 때만 보여 준다
                        Row(
                            Modifier.align(Alignment.TopCenter).offset(y = 794.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.Bottom,
                        ) {
                            when {
                                sanctionedUntil != null -> {
                                    val d = sanctionedUntil.atZone(java.time.ZoneId.systemDefault())
                                    Text("${d.monthValue}월 ${d.dayOfMonth}일까지 올리기가 제한돼요", style = TodokText.Hint12Regular, color = Color(0xFFD93E36), maxLines = 1)
                                }
                                lettersLeft == 0 -> Text("오늘은 충분히 보내주셨어요", style = TodokText.Hint12Regular, color = TodokColors.G5, maxLines = 1)
                                else -> {
                                    Text("목소리로 따뜻한 위로를 전해보세요", style = TodokText.Hint12Regular, color = TodokColors.G5, maxLines = 1)
                                    if (lettersLeft != null) Text("(남은 편지 ${lettersLeft}통)", style = TodokText.Hint12SemiBold, color = TodokColors.CoralPrimary, maxLines = 1)
                                }
                            }
                        }
                        Box(
                            Modifier.align(Alignment.TopCenter).offset(y = 825.dp).width(362.dp).height(58.dp)
                                .clip(RoundedCornerShape(16.dp)).background(TodokColors.CoralPrimary)
                                .clickable(role = Role.Button, onClick = onStart),
                            contentAlignment = Alignment.Center,
                        ) { Text("답장하기", style = TodokText.ButtonLarge, color = androidx.compose.ui.graphics.Color.White, maxLines = 1) }
                    }
                }
            }
        }
        Column(Modifier.fillMaxSize().padding(top = topInset)) { TitleBar("", onBack) }
        NavBarScrim() // 피그마 Navigation bar 의 회색 그라데이션
    }
}

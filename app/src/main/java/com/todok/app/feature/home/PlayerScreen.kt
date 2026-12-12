package com.todok.app.feature.home

import com.todok.app.core.designsystem.TodokToastHost
import androidx.compose.runtime.withFrameNanos
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.todok.app.R
import com.todok.app.core.audio.AudioPlayer
import com.todok.app.core.audio.PlaybackState
import com.todok.app.core.designsystem.ConfirmDialog
import com.todok.app.core.designsystem.ProfileAvatar
import com.todok.app.core.designsystem.ErrorBox
import com.todok.app.core.designsystem.LoadingBox
import com.todok.app.core.designsystem.StatusBarIcons
import com.todok.app.core.designsystem.TodokColors
import com.todok.app.core.designsystem.TodokText
import com.todok.app.core.designsystem.verticalScrollbar
import com.todok.app.core.ui.CollectMessages
import com.todok.app.core.ui.Load
import com.todok.app.core.ui.PlaybackViewModel
import com.todok.app.core.ui.SecureScreen
import com.todok.app.core.ui.formatMs
import com.todok.app.core.ui.loadCatching
import com.todok.app.domain.model.ReactionType
import com.todok.app.domain.model.Reading
import com.todok.app.domain.model.ReportReason
import com.todok.app.domain.model.ReportTarget
import com.todok.app.domain.repository.CommonRepository
import com.todok.app.domain.repository.ReadingRepository
import com.todok.app.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PlayerUi(val reading: Reading, val isMine: Boolean, val others: List<Reading>)

@HiltViewModel
class PlayerViewModel @Inject constructor(
    handle: SavedStateHandle,
    private val readings: ReadingRepository,
    private val common: CommonRepository,
    player: AudioPlayer,
) : PlaybackViewModel(player) {
    private val readingId = handle.toRoute<Routes.Player>().readingId
    private var streamUrl: String? = null

    private val _ui = MutableStateFlow<Load<PlayerUi>>(Load.Loading)
    val ui: StateFlow<Load<PlayerUi>> = _ui.asStateFlow()
    private val _reactionTypes = MutableStateFlow<List<ReactionType>>(emptyList())
    val reactionTypes: StateFlow<List<ReactionType>> = _reactionTypes.asStateFlow()
    private val _reportReasons = MutableStateFlow<List<ReportReason>>(emptyList())
    val reportReasons: StateFlow<List<ReportReason>> = _reportReasons.asStateFlow()
    private val _bookmarked = MutableStateFlow(false)
    val bookmarked: StateFlow<Boolean> = _bookmarked.asStateFlow()
    private val _reported = MutableStateFlow(false)
    private val _myStatus = MutableStateFlow<com.todok.app.domain.model.ContentStatus?>(null)
    /** 내 낭독일 때만: 공개중 · 비공개 등 상태(상단 칩과 설정 시트에 쓴다) */
    val myStatus: StateFlow<com.todok.app.domain.model.ContentStatus?> = _myStatus.asStateFlow()

    /** 신고가 접수됨 → 화면에 "신고가 접수됐어요" 시트를 보여 준다(L5) */
    val reported: StateFlow<Boolean> = _reported.asStateFlow()
    private val _closed = Channel<Unit>(Channel.BUFFERED)
    val closed = _closed.receiveAsFlow()

    init { load() }

    fun load() {
        _ui.value = Load.Loading
        viewModelScope.launch {
            _ui.value = loadCatching {
                val r = readings.reading(readingId)
                val stream = readings.streamUrl(readingId)          // 짧은 서명 URL, 스트리밍 전용
                val others = readings.otherVoices(r.passageId, r.id)
                _bookmarked.value = r.bookmarked
                streamUrl = stream.url
                player.playUrl(stream.url, autoPlay = false) // 들어오면 바로 재생하지 않고, 재생 버튼을 눌러야 시작한다
                if (stream.isMine || r.isMine) runCatching { _myStatus.value = readings.myReading(readingId).status }
                PlayerUi(r, stream.isMine, others)
            }
            runCatching { _reactionTypes.value = common.reactionTypes(); _reportReasons.value = common.reportReasons() }
        }
    }

    /** 재생이 끊겼을 때 같은 주소로 다시 불러온다(L2-02 "다시 불러올게요") */
    fun retry() { streamUrl?.let { player.playUrl(it, autoPlay = true) } }

    fun react(t: ReactionType) = launchCatching {
        readings.react(readingId, t.code)
        toast("마음을 전했어요 ${t.emoji}")
    }

    fun toggleBookmark() = launchCatching {
        val next = !_bookmarked.value
        readings.setBookmark(readingId, next)
        _bookmarked.value = next
    }

    fun report(reason: ReportReason, detail: String? = null) = launchCatching {
        pausePlayback()
        common.report(ReportTarget.READING, readingId, reason.code, detail)
        _reported.value = true   // 바로 닫지 않고 완료 시트(L5)를 보여 준 뒤 [돌아가기] 로 닫는다
    }

    /** 설정 시트의 [낭독 공개] · [낭독 비공개]: 내 낭독 상세와 같은 동작 */
    fun setPublic(publish: Boolean, done: (String) -> Unit) = launchCatching {
        val st = _myStatus.value
        when {
            !publish && st == com.todok.app.domain.model.ContentStatus.PUBLISHED -> { pausePlayback(); readings.withdraw(readingId); _myStatus.value = com.todok.app.domain.model.ContentStatus.WITHDRAWN; done("비공개처리 되었어요") }
            publish && st == com.todok.app.domain.model.ContentStatus.WITHDRAWN -> { readings.republish(readingId); _myStatus.value = com.todok.app.domain.model.ContentStatus.PUBLISHED; done("공개되었어요") }
        }
    }

    fun withdraw() = launchCatching { pausePlayback(); readings.withdraw(readingId); _closed.trySend(Unit) }
    fun delete() = launchCatching { pausePlayback(); readings.delete(readingId); _closed.trySend(Unit) }
}

/** L2 재생 (연결 화면): 상태는 ViewModel, 그리는 일은 [PlayerContent] */
@Composable
fun PlayerScreen(onBack: () -> Unit, onOpenOther: (String) -> Unit, vm: PlayerViewModel = hiltViewModel()) {
    SecureScreen()
    val ui by vm.ui.collectAsStateWithLifecycle()
    val playback by vm.playback.collectAsStateWithLifecycle()
    val types by vm.reactionTypes.collectAsStateWithLifecycle()
    val reasons by vm.reportReasons.collectAsStateWithLifecycle()
    val reported by vm.reported.collectAsStateWithLifecycle()
    val myStatus by vm.myStatus.collectAsStateWithLifecycle()
    var settingsOpen by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    CollectMessages(vm.messages, snackbar)
    LaunchedEffect(Unit) { vm.closed.collect { onBack() } }

    var showReaction by remember { mutableStateOf(false) }
    var showReport by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<String?>(null) } // "withdraw" | "delete"
    var autoShown by remember { mutableStateOf(false) }
    val isMineNow = (ui as? Load.Success)?.data?.let { it.isMine || it.reading.isMine } == true
    LaunchedEffect(playback.ended) { if (playback.ended && !autoShown && types.isNotEmpty() && !isMineNow) { autoShown = true; showReaction = true } } // 재생이 끝나면 응원 시트

    // 화면에 보이는 길이(낭독 길이)와 실제 재생이 같아야 하므로, 재생 위치가 그 길이에 닿으면 끝난 것으로 본다.
    val listed = ((ui as? Load.Success)?.data?.reading?.durationSec ?: 0) * 1000L
    val totalMs = if (playback.durationMs > 0) playback.durationMs else listed // 실제 파일 길이가 있으면 그것을 써야 막대가 끝까지 간다
    LaunchedEffect(playback.positionMs, playback.isPlaying, totalMs) {
        if (totalMs > 0 && playback.isPlaying && playback.positionMs >= totalMs) {
            vm.pausePlayback(); vm.seekTo(0)
            if (!autoShown && types.isNotEmpty() && !isMineNow) { autoShown = true; showReaction = true }
        }
    }

    // 재생이 끊기면(L2-02) 잠시 뒤 자동으로 다시 불러온다. 계속 실패하면 끊긴 모습 그대로 둔다.
    var retries by remember { mutableIntStateOf(0) }
    LaunchedEffect(playback.failed, retries) {
        if (playback.failed && retries < 3) { delay(1500); retries += 1; vm.retry() }
        if (!playback.failed && playback.isPlaying) retries = 0
    }

    Box(Modifier.fillMaxSize()) {
        PlayerContent(
            ui = ui, playback = playback,
            onBack = onBack, onToggle = vm::togglePlay, onSeek = vm::seekTo, onSpeed = vm::setSpeed,
            onReport = { showReport = true }, onReact = { showReaction = true },
            onOpenOther = onOpenOther, onRetryLoad = vm::load,
            onWithdraw = { confirm = "withdraw" }, onDelete = { confirm = "delete" },
            myStatus = myStatus, onSettings = { settingsOpen = true },
        )
        // 하단 탭과 시스템 내비게이션 바에 가려지지 않도록 위쪽에 띄운다
        TodokToastHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 200.dp))
    }

    if (settingsOpen) com.todok.app.feature.mypage.ReadingSettingsSheet(
        status = myStatus,
        onPublic = { settingsOpen = false; vm.setPublic(true) { }; },
        onPrivate = { settingsOpen = false; vm.setPublic(false) { } },
        onDelete = { settingsOpen = false; confirm = "delete" },
        onDismiss = { settingsOpen = false },
    )
    if (showReaction) ListenReactionSheet(types, onPick = { showReaction = false; vm.react(it) }, onDismiss = { showReaction = false })
    if (showReport) ListenReportSheet(reasons, onSubmit = { reason, note -> showReport = false; vm.report(reason, note) }, onDismiss = { showReport = false })
    if (reported) ListenReportDoneSheet(onBack = onBack)
    when (confirm) {
        "withdraw" -> ConfirmDialog("이 낭독을 내릴까요?", "내리기", onConfirm = { confirm = null; vm.withdraw() }, onDismiss = { confirm = null })
        "delete" -> ConfirmDialog("삭제하면 되돌릴 수 없어요", "삭제", onConfirm = { confirm = null; vm.delete() }, onDismiss = { confirm = null })
    }
}

private val PlayGradient = Brush.verticalGradient(listOf(Color(0xFFFF7D5E), Color(0xFFFF5937)))
private val ListenGlow = Brush.verticalGradient(listOf(Color(0x00FFDDD0), Color(0xFFFFDDD0)))
private val Speeds = listOf(1f, 1.25f, 1.5f, 0.75f)

/**
 * L2-01 재생 / L2-02 재생 실패. 628 폭 프레임(높이 1362)은 412 폭 디자인(높이 893)의 1.5252 배라서 값을 나눠 옮겼다.
 * 위에서부터: 제목 바(< 글 제목 … 신고) · 낭독자 한 줄 · 글 카드(스크롤 · 아래 흐려짐) · 진행 막대 · 시간 · 재생 버튼 + 속도 + 응원 보내기 ·
 * "이 글의 다른 목소리" 가로 목록. 하단 탭은 홈이 선택된 채로 보인다.
 */
@Composable
fun PlayerContent(
    ui: Load<PlayerUi>,
    playback: PlaybackState,
    onBack: () -> Unit,
    onToggle: () -> Unit,
    onSeek: (Long) -> Unit,
    onSpeed: (Float) -> Unit,
    onReport: () -> Unit,
    onReact: () -> Unit,
    onOpenOther: (String) -> Unit,
    onRetryLoad: () -> Unit,
    onWithdraw: () -> Unit,
    onDelete: () -> Unit,
    myStatus: com.todok.app.domain.model.ContentStatus? = null,
    onSettings: () -> Unit = {},
) {
    StatusBarIcons(light = false)
    val topInset = maxOf(44.dp, WindowInsets.statusBars.asPaddingValues().calculateTopPadding())
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.White)) {
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(maxHeight * (287f / 893f)).background(ListenGlow))
        Column(Modifier.fillMaxSize().padding(top = topInset)) {
            val data = (ui as? Load.Success)?.data
            PlayerBar(data?.reading?.passageTitle.orEmpty(), isMine = data?.isMine == true, onBack, onReport, onWithdraw, onDelete, myStatus, onSettings)
            when (ui) {
                Load.Loading -> LoadingBox()
                is Load.Error -> ErrorBox(ui.message, onRetryLoad)
                is Load.Success -> PlayerBody(ui.data, playback, onToggle, onSeek, onSpeed, onReact, onOpenOther)
            }
        }
    }
}

/** 제목 바: 왼쪽 < · 글 제목(왼쪽 40) · 오른쪽 신고(내 낭독이면 관리 메뉴). 높이 44 */
@Composable
private fun PlayerBar(title: String, isMine: Boolean, onBack: () -> Unit, onReport: () -> Unit, onWithdraw: () -> Unit, onDelete: () -> Unit, myStatus: com.todok.app.domain.model.ContentStatus?, onSettings: () -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth().height(44.dp)) {
        Box(
            Modifier.align(Alignment.CenterStart).padding(start = 6.dp).size(44.dp).clip(CircleShape)
                .clickable(role = Role.Button, onClickLabel = "뒤로", onClick = onBack),
            contentAlignment = Alignment.Center,
        ) { Image(painterResource(R.drawable.ic_back_arrow), contentDescription = "뒤로") }
        com.todok.app.core.designsystem.FitText(
            title, TodokText.PlayerTitle, TodokColors.Ink, Modifier.align(Alignment.CenterStart).padding(start = 40.dp, end = if (isMine) 150.dp else 90.dp), maxLines = 1,
        )
        if (isMine) {
            // 내 낭독: 내 낭독 관리와 같은 공개 상태 칩 + 점 세 개(설정 시트)
            Row(Modifier.align(Alignment.CenterEnd).padding(end = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                if (myStatus != null) com.todok.app.feature.mypage.MyStatusChip(myStatus)
                Box(
                    Modifier.size(36.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = "설정", onClick = onSettings),
                    contentAlignment = Alignment.Center,
                ) { androidx.compose.material3.Icon(painterResource(R.drawable.ic_set_dots), contentDescription = "설정", tint = Color.Unspecified) }
            }
        } else Box(Modifier.align(Alignment.CenterEnd).padding(end = 26.dp)) {
            Text(
                "신고", style = TodokText.ListSub, color = TodokColors.G5,
                modifier = Modifier.clip(RoundedCornerShape(10.dp))
                    .clickable(role = Role.Button) { onReport() }
                    .padding(horizontal = 6.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun PlayerBody(
    data: PlayerUi,
    pb: PlaybackState,
    onToggle: () -> Unit,
    onSeek: (Long) -> Unit,
    onSpeed: (Float) -> Unit,
    onReact: () -> Unit,
    onOpenOther: (String) -> Unit,
) {
    val r = data.reading
    Column(Modifier.fillMaxSize()) {
        // 낭독자 한 줄: 색 동그라미 23.4 + "닉네임 · 길이"
        Row(Modifier.padding(start = 39.dp, top = 1.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ProfileAvatar(r.readerIconId, 23.4.dp)
            Text("${r.readerNickname} · ${durationText(r.durationSec)}", style = TodokText.ListSub, color = TodokColors.G5)
        }
        Spacer(Modifier.height(48.dp))
        ScriptCard(r.passageBody, Modifier.padding(horizontal = 33.dp).fillMaxWidth().height(290.5.dp))
        Spacer(Modifier.height(16.8.dp))
        val total = if (pb.durationMs > 0) pb.durationMs else r.durationSec * 1000L // 실제 파일 길이가 있으면 그것을 쓴다(막대가 끝까지 간다)
        ProgressBar(if (pb.ended) total else pb.positionMs, total, pb.isPlaying, pb.speed, onSeek, Modifier.padding(horizontal = 36.dp))
        Spacer(Modifier.height(3.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 36.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatMs(pb.positionMs.coerceAtMost(total)), style = TodokText.TimeLabel, color = Color(0xFFFF7C62))
            Text(formatMs(total), style = TodokText.TimeLabel, color = Color(0xFFFF7C62))
        }
        Spacer(Modifier.height(7.3.dp))
        Row(Modifier.fillMaxWidth().padding(start = 36.dp, end = 30.dp), verticalAlignment = Alignment.CenterVertically) {
            PlayButton(pb, onToggle)
            Spacer(Modifier.width(16.4.dp))
            if (pb.failed) {
                // L2-02: 칩 대신 "잠깐 끊겼어요. 다시 불러올게요"
                Spacer(Modifier.width(34.dp))
                Box(Modifier.size(9.3.dp).clip(CircleShape).background(TodokColors.CoralPrimary))
                Spacer(Modifier.width(8.dp))
                Text("잠깐 끊겼어요. 다시 불러올게요", style = TodokText.Chip13, color = TodokColors.G6, maxLines = 1)
            } else {
                SpeedChip(pb.speed) {
                    val i = Speeds.indexOf(pb.speed).let { if (it < 0) 0 else it }
                    onSpeed(Speeds[(i + 1) % Speeds.size])
                }
                Spacer(Modifier.weight(1f))
                if (!data.isMine) {
                    Box(
                        Modifier.clip(RoundedCornerShape(22.4.dp)).background(TodokColors.CoralPrimary)
                            .clickable(role = Role.Button, onClick = onReact)
                            .padding(horizontal = 15.dp, vertical = 7.5.dp),
                    ) { Text("응원 보내기", style = TodokText.Chip13Semi, color = Color.White, maxLines = 1) }
                }
            }
        }
        if (data.others.isNotEmpty()) {
            Spacer(Modifier.height(35.dp))
            Text("이 글의 다른 목소리", style = TodokText.SectionTitle, color = Color.Black, modifier = Modifier.padding(start = 39.dp))
            Spacer(Modifier.height(9.4.dp))
            LazyRow(contentPadding = PaddingValues(horizontal = 39.dp), horizontalArrangement = Arrangement.spacedBy(18.8.dp)) {
                items(data.others, key = { it.id }) { o ->
                    // 아바타 아래에 낭독자 닉네임을 한 줄로 보이고, 아바타 폭보다 길면 끝을 "…" 로 줄인다
                    Column(Modifier.width(69.1.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        ProfileAvatar(
                            o.readerIconId, 69.1.dp,
                            // 눌렀을 때 물결(눌림 모양)도 같은 크기의 원이 되도록 clip 을 clickable 앞에 둔다
                            Modifier.clip(CircleShape).clickable(role = Role.Button, onClickLabel = "${o.readerNickname} 목소리 듣기") { onOpenOther(o.id) },
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            o.readerNickname.ifBlank { "익명" },
                            style = TodokText.style(androidx.compose.ui.text.font.FontWeight.Medium, 12f, 16f, 0.3f), color = TodokColors.G6,
                            maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

private fun durationText(sec: Int) = when {
    sec < 60 -> "${sec}s"
    sec % 60 == 0 -> "${sec / 60}m"
    else -> "${sec / 60}m ${sec % 60}s"
}

/** 글 카드: 흰 바탕 · 살구 테두리 · 모서리 11 · 안쪽 글자는 스크롤되고 아래쪽이 흰색으로 흐려진다. 스크롤바는 카드 안에만. */
@Composable
private fun ScriptCard(body: String, modifier: Modifier) {
    val shape = RoundedCornerShape(11.2.dp)
    val scroll = rememberScrollState()
    Box(
        modifier.clip(shape).background(Color.White).border(0.93.dp, TodokColors.CoralLight, shape)
            .verticalScrollbar(scroll, endPadding = 8.dp, verticalPadding = 14.dp),
    ) {
        Text(
            body, style = TodokText.ListenScript, color = TodokColors.Ink,
            modifier = Modifier.verticalScroll(scroll).padding(start = 35.dp, end = 43.dp, top = 31.8.dp, bottom = 100.dp),
        )
        Box(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 13.dp).padding(horizontal = 13.dp).fillMaxWidth().height(128.dp)
                .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0f), Color.White))),
        )
    }
}

/** 진행 막대: 높이 5.6 · 흰 바탕 + 살구 테두리 · 채움 #EF662A. 누르거나 끌면 그 위치로 이동한다. 전체 길이는 낭독 길이(totalMs). */
@Composable
private fun ProgressBar(positionMs: Long, totalMs: Long, isPlaying: Boolean, speed: Float, onSeek: (Long) -> Unit, modifier: Modifier = Modifier) {
    // 재생 위치는 0.1초마다만 들어오므로 그대로 쓰면 막대가 뚝뚝 끊긴다. 마지막으로 받은 위치에서 "그 뒤로 흐른 시간 × 재생 속도"를
    // 화면 프레임(초당 약 60번)마다 더해 이어서 그린다. 새 위치가 들어오면 그 값으로 다시 맞추고, 멈춰 있거나 이동(탭·끌기)하면 바로 그 자리로 간다.
    var fraction by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(positionMs, isPlaying, totalMs, speed) {
        fun at(ms: Float) = if (totalMs > 0) (ms / totalMs).coerceIn(0f, 1f) else 0f
        fraction = at(positionMs.toFloat())
        if (isPlaying && totalMs > 0) {
            val startNanos = withFrameNanos { it }
            while (true) {
                val now = withFrameNanos { it }
                fraction = at(positionMs + (now - startNanos) / 1_000_000f * speed)
            }
        }
    }
    var widthPx by remember { mutableFloatStateOf(1f) }
    fun seekAt(x: Float) { if (totalMs > 0) onSeek((x / widthPx * totalMs).toLong().coerceIn(0L, totalMs)) }
    Box(
        modifier.fillMaxWidth().height(12.dp)
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(totalMs) { detectTapGestures { o -> seekAt(o.x) } }
            .pointerInput(totalMs) { detectHorizontalDragGestures { change, _ -> seekAt(change.position.x) } },
        contentAlignment = Alignment.TopStart,
    ) {
        val track = RoundedCornerShape(2.8.dp)
        Box(Modifier.fillMaxWidth().height(5.6.dp).clip(track).background(Color.White).border(0.93.dp, TodokColors.CoralLight, track))
        Box(Modifier.fillMaxWidth(fraction).height(5.6.dp).clip(track).background(Color(0xFFEF662A)))
    }
}

/** 큰 재생 버튼: 지름 67.3 · 위아래로 #FF7D5E → #FF5937. 불러오는 중이거나 끊겼으면 흰 로딩 표시 */
@Composable
internal fun PlayButton(pb: PlaybackState, onToggle: () -> Unit, brush: Brush = PlayGradient) {
    Box(
        Modifier.size(67.3.dp).clip(CircleShape).background(brush)
            .clickable(role = Role.Button, onClickLabel = if (pb.isPlaying) "일시정지" else "재생", onClick = onToggle),
        contentAlignment = Alignment.Center,
    ) {
        when {
            pb.failed || pb.isBuffering -> CircularProgressIndicator(Modifier.size(30.dp), color = Color.White, strokeWidth = 3.dp)
            pb.isPlaying -> Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(2) { Box(Modifier.width(7.dp).height(26.dp).clip(RoundedCornerShape(3.dp)).background(Color.White)) }
            }
            else -> Image(painterResource(R.drawable.ic_play_white), contentDescription = null, modifier = Modifier.size(34.dp))
        }
    }
}

@Composable
private fun SpeedChip(speed: Float, onClick: () -> Unit) {
    val shape = RoundedCornerShape(22.4.dp)
    Box(
        Modifier.clip(shape).background(Color.White).border(0.93.dp, TodokColors.CoralLight, shape)
            .clickable(role = Role.Button, onClickLabel = "재생 속도 바꾸기", onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 7.5.dp),
    ) { Text(if (speed == 1f) "1.0x" else "${speed}x", style = TodokText.Chip13, color = Color(0xFFFF7C62), maxLines = 1) }
}

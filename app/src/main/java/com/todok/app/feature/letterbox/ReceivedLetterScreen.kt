package com.todok.app.feature.letterbox

import com.todok.app.core.ui.DEBUG_PANELS
import com.todok.app.core.designsystem.TodokToastHost
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.drawBehind
import com.todok.app.BuildConfig
import com.todok.app.R
import com.todok.app.core.audio.PlaybackState
import com.todok.app.feature.home.ListenReactionSheet
import com.todok.app.feature.home.ListenReportSheet
import com.todok.app.feature.home.PlayButton
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.todok.app.core.audio.AudioPlayer
import com.todok.app.core.designsystem.*
import com.todok.app.core.ui.*
import com.todok.app.domain.model.*
import com.todok.app.domain.repository.CommonRepository
import com.todok.app.domain.repository.LetterRepository
import com.todok.app.feature.common.PlaybackControls
import com.todok.app.feature.common.ReactionSheet
import com.todok.app.feature.common.ReportSheet
import com.todok.app.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ReceivedLetterViewModel @Inject constructor(
    handle: SavedStateHandle,
    private val letters: LetterRepository,
    private val common: CommonRepository,
    player: AudioPlayer,
) : PlaybackViewModel(player) {
    private val letterId = handle.toRoute<Routes.ReceivedLetter>().letterId

    private val _letter = MutableStateFlow<Load<LetterOpenResult>>(Load.Loading)
    val letter: StateFlow<Load<LetterOpenResult>> = _letter.asStateFlow()
    private val _bookmarked = MutableStateFlow(false)
    val bookmarked: StateFlow<Boolean> = _bookmarked.asStateFlow()
    private val _bookmarkFull = MutableStateFlow(false)
    val bookmarkFull: StateFlow<Boolean> = _bookmarkFull.asStateFlow()
    private val _reactionTypes = MutableStateFlow<List<ReactionType>>(emptyList())
    val reactionTypes: StateFlow<List<ReactionType>> = _reactionTypes.asStateFlow()
    private val _reportReasons = MutableStateFlow<List<ReportReason>>(emptyList())
    val reportReasons: StateFlow<List<ReportReason>> = _reportReasons.asStateFlow()
    private val _closed = Channel<Unit>(Channel.BUFFERED)
    val closed = _closed.receiveAsFlow()

    init { load() }

    fun load() {
        _letter.value = Load.Loading
        viewModelScope.launch {
            _letter.value = loadCatching {
                val r = letters.open(letterId) // 처음 열면 이때부터 24시간
                _bookmarked.value = r.letter.bookmarked
                player.playUrl(r.streamUrl)
                r
            }
            runCatching { _reactionTypes.value = common.reactionTypes(); _reportReasons.value = common.reportReasons() }
        }
    }

    fun react(t: ReactionType) = launchCatching { letters.react(letterId, t.code); toast("마음을 전했어요 ${t.emoji}") }

    /** 북마크 30개가 차 있으면 팝업(LT-11)으로 가장 오래된 1개 삭제에 동의를 받는다 */
    fun toggleBookmark() = launchCatching(onError = { e ->
        if ((e as? TodokException)?.code == ErrorCode.BOOKMARK_FULL) _bookmarkFull.value = true else toast(e.userMessage())
    }) {
        val next = !_bookmarked.value
        // 열어 본 지 24시간이 지난 편지는 북마크로만 남아 있던 것이라, 해제하면 바로 사라진다 → 화면을 닫는다
        val gone = !next && (_letter.value as? Load.Success)?.data?.letter?.pastKeepWindow() == true
        letters.setBookmark(letterId, next)
        _bookmarked.value = next
        if (gone) { pausePlayback(); _closed.trySend(Unit) }
    }

    fun confirmReplaceOldest() = launchCatching {
        _bookmarkFull.value = false
        letters.setBookmark(letterId, true, replaceOldest = true)
        _bookmarked.value = true
    }
    fun dismissBookmarkFull() { _bookmarkFull.value = false }

    fun report(reason: ReportReason, detail: String? = null) = launchCatching {
        pausePlayback()
        common.report(ReportTarget.LETTER, letterId, reason.code, detail)
        toast("신고가 접수됐어요. 이 목소리는 보이지 않아요")
        _closed.trySend(Unit)
    }
}

/** M3 받은 편지 재생 (+ M3-02 북마크 가득 참 팝업, M3-03 불러오기 실패) */
@Composable
fun ReceivedLetterScreen(onBack: () -> Unit, vm: ReceivedLetterViewModel = hiltViewModel()) {
    SecureScreen()
    val letter by vm.letter.collectAsStateWithLifecycle()
    val playback by vm.playback.collectAsStateWithLifecycle()
    val bookmarked by vm.bookmarked.collectAsStateWithLifecycle()
    val full by vm.bookmarkFull.collectAsStateWithLifecycle()
    val types by vm.reactionTypes.collectAsStateWithLifecycle()
    val reasons by vm.reportReasons.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    CollectMessages(vm.messages, snackbar)
    LaunchedEffect(Unit) { vm.closed.collect { onBack() } }
    var showReaction by remember { mutableStateOf(false) }
    var showReport by remember { mutableStateOf(false) }
    var showUnbookmark by remember { mutableStateOf(false) }
    // 디버그 빌드 전용 시연: 불러오기 실패(M3-03) · 북마크 가득 참 팝업(M3-02)을 바로 볼 수 있게 한다
    var demo by rememberSaveable { mutableIntStateOf(0) } // 0 실제, 1 북마크 가득, 2 불러오기 실패
    val shownLetter = if (DEBUG_PANELS && demo == 2) Load.Error("연결 상태를 확인하고 다시 시도해 주세요") else letter
    val showFull = full || (DEBUG_PANELS && demo == 1)

    Box(Modifier.fillMaxSize()) {
        ReceivedLetterContent(
            letter = shownLetter, playback = playback, bookmarked = bookmarked,
            onBack = onBack, onToggle = vm::togglePlay, onSeek = vm::seekTo,
            // 열어 본 지 24시간이 지난 편지는 북마크를 해제하면 사라지므로 먼저 안내한다(24시간 안이면 안내 없이 해제)
            onBookmark = {
                val gone = (letter as? Load.Success)?.data?.letter?.pastKeepWindow() == true
                if (bookmarked && gone) showUnbookmark = true else vm.toggleBookmark()
            }, onReport = { showReport = true }, onReact = { showReaction = true },
            onRetry = { demo = 0; vm.load() },
        )
        TodokToastHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 120.dp))
        if (DEBUG_PANELS) {
            Row(Modifier.align(Alignment.TopCenter).padding(top = 94.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("실제", "북마크 가득", "불러오기 실패").forEachIndexed { i, label ->
                    Text(
                        label, style = TodokText.Hint12Regular, maxLines = 1,
                        color = if (demo == i) Color.White else Color(0xFF333333),
                        modifier = Modifier.clip(RoundedCornerShape(12.dp))
                            .background(if (demo == i) Color(0xFF444444) else Color(0xCCFFFFFF))
                            .clickable { demo = i }
                            .padding(horizontal = 9.dp, vertical = 3.dp),
                    )
                }
            }
        }
    }

    // 응원 · 신고 시트는 청취(L3 · L4)와 같은 디자인
    if (showReaction) ListenReactionSheet(
        types, onPick = { showReaction = false; vm.react(it) }, onDismiss = { showReaction = false },
        title = "보낸 분에게 응원을 보내요",
    )
    if (showReport) ListenReportSheet(reasons, onSubmit = { reason, note -> showReport = false; vm.report(reason, note) }, onDismiss = { showReport = false })
    if (showUnbookmark) TodokModal(
        title = "북마크를 해제할까요?",
        body = "해제하면 이 편지는 사라져요.",
        dismissText = "취소", confirmText = "해제", centered = true,
        onDismiss = { showUnbookmark = false },
        onConfirm = { showUnbookmark = false; vm.toggleBookmark() },
    )
    if (showFull) TodokModal(
        title = "북마크가 가득 찼어요",
        body = "가장 오래된 북마크 1개가 삭제돼요.\n저장할까요?",
        dismissText = "취소", confirmText = "저장", centered = true,
        onDismiss = { demo = 0; vm.dismissBookmarkFull() },
        onConfirm = { if (full) vm.confirmReplaceOldest(); demo = 0 },
    )
}

private val ChipCoral = Color(0x99FED6CC) // Main_coral/100 60%


/**
 * M3 받은 편지 재생. 피그마 412×955 프레임 그대로: 헤더(y=44) · 편지 카드(y=116) · 진행 막대(y=653) · 재생 버튼 · [응원 보내기](y=781).
 * 헤더 아래는 화면 높이 비율(955 기준)로 같이 키우고 줄여 기종이 달라도 같은 비율이 나온다.
 */
@Composable
fun ReceivedLetterContent(
    letter: Load<LetterOpenResult>,
    playback: PlaybackState,
    bookmarked: Boolean,
    onBack: () -> Unit,
    onToggle: () -> Unit,
    onSeek: (Long) -> Unit,
    onBookmark: () -> Unit,
    onReport: () -> Unit,
    onReact: () -> Unit,
    onRetry: () -> Unit,
) {
    StatusBarIcons(light = false)
    val topInset = maxOf(44.dp, WindowInsets.statusBars.asPaddingValues().calculateTopPadding())
    BoxWithConstraints(
        Modifier.fillMaxSize().background(Color.White)
            .background(Brush.verticalGradient(0.424f to Color.White, 1f to TodokColors.CoralLight)),
    ) {
        val k = maxHeight.value / 955f
        val base = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(base.density * k, base.fontScale)) {
            Box(Modifier.fillMaxSize()) {
                when (letter) {
                    Load.Loading -> Box(Modifier.fillMaxSize().padding(top = 92.dp)) { LoadingBox() }
                    is Load.Error -> LoadFailed(onRetry)
                    is Load.Success -> {
                        val r = letter.data
                        Box(Modifier.align(Alignment.TopCenter).offset(y = 116.dp)) {
                            ReceivedCard(
                                title = r.letter.title, ago = r.letter.receivedAt.agoText(), nickname = r.letter.senderNickname,
                                body = r.body,
                                remaining = r.letter.expiresAt?.takeIf { !bookmarked }?.remainingDetailText(), // "1시간 40분 남음"
                                onReport = onReport,
                            )
                        }
                        Column(
                            Modifier.offset(y = 653.dp).fillMaxWidth().padding(horizontal = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            LetterProgress(playback, onSeek)
                            Spacer(Modifier.height(10.dp))
                            PlayButton(playback, onToggle, brush = androidx.compose.ui.graphics.SolidColor(TodokColors.CoralPrimary)) // M3 의 재생 버튼은 단색
                        }
                        Box(
                            Modifier.align(Alignment.TopCenter).offset(y = 781.dp).width(362.dp).height(58.dp)
                                .clip(RoundedCornerShape(16.dp)).background(TodokColors.CoralPrimary)
                                .clickable(role = Role.Button, onClick = onReact),
                            contentAlignment = Alignment.Center,
                        ) { Text("응원 보내기", style = TodokText.ButtonLarge, color = Color.White, maxLines = 1) }
                    }
                }
            }
        }
        // 헤더는 상태바 바로 아래에 실제 크기 그대로
        ReceivedHeader(bookmarked, onBack, onBookmark, Modifier.padding(top = topInset))
    }
}

/** 헤더: < 받은 편지 … 북마크. 높이 48 · 좌우 20 · 아이콘 24 · 제목 20 SemiBold */
@Composable
private fun ReceivedHeader(bookmarked: Boolean, onBack: () -> Unit, onBookmark: () -> Unit, modifier: Modifier) {
    Row(modifier.fillMaxWidth().height(48.dp).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        IconTap(R.drawable.ic_chevron_left, "뒤로", onBack)
        Spacer(Modifier.width(10.dp))
        Text("받은 편지", style = TodokText.SheetHeading, color = TodokColors.Ink, maxLines = 1, modifier = Modifier.weight(1f))
        IconTap(
            if (bookmarked) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark_outline,
            if (bookmarked) "북마크 해제" else "북마크", onBookmark,
        )
    }
}

/** 24 아이콘. 누름 효과는 아이콘을 감싸는 원(지름 40) 모양 */
@Composable
internal fun IconTap(icon: Int, label: String, onClick: () -> Unit) {
    Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.requiredSize(40.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = label, onClick = onClick))
        Image(painterResource(icon), contentDescription = label)
    }
}

/**
 * 편지 카드(Card/Letter/Recieved): 324 폭. 위에 회색 접힌 탭(높이 79, 위 모서리 18)이 살짝 보이고, 그 위에 흰 카드(테두리 #FFDDD0, 모서리 18)가 58 아래에서 시작한다.
 * 흰 카드: 보낸 사람(동그란 사진 42 · "○○ 님의 답변" · 시간) · 줄 노트 본문(높이 239, 줄 간격 43) · 신고 / 남은 시간 칩.
 */
@Composable
private fun ReceivedCard(title: String, ago: String, nickname: String, body: String, remaining: String?, onReport: () -> Unit) {
    Box(Modifier.width(324.dp)) {
        Row(
            Modifier.fillMaxWidth().height(79.dp).clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)).background(TodokColors.G2)
                .padding(horizontal = 22.dp, vertical = 17.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top,
        ) {
            Row(Modifier.height(24.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = TodokText.Body1SemiBold, color = TodokColors.G5, maxLines = 1, modifier = Modifier.widthIn(max = 170.dp))
                Text(ago, style = TodokText.TagSmall, color = TodokColors.G5, maxLines = 1)
            }
            Image(painterResource(R.drawable.ic_arrow_up_right), contentDescription = null)
        }
        // 흰 카드(보낸 사람 · 줄 노트 본문 · 신고/남은 시간)는 요청 상세(W1)와 같은 모양이라 NoteSheet 로 함께 쓴다
        NoteSheet(
            avatar = R.drawable.avatar_chunsik, name = nickname, nameSuffix = " 님의 답변", sub = ago,
            title = title, body = body, chip = remaining, onReport = onReport,
            modifier = Modifier.padding(top = 58.dp),
        )
    }
}

/**
 * 진행 막대(Player): 높이 7 · 바탕 #EAE9E8 · 채움은 #FFECE7 → #FF7D5E 그라데이션. 아래에 지난 시간 / 남은 시간(−).
 * 재생 위치는 0.1초마다만 들어오므로 그 사이를 프레임마다 이어서 그려 뚝뚝 끊기지 않게 한다. 누르거나 끌면 그 위치로 이동.
 */
@Composable
internal fun LetterProgress(pb: PlaybackState, onSeek: (Long) -> Unit) {
    val total = pb.durationMs
    var fraction by remember { mutableFloatStateOf(0f) }
    val pos by rememberUpdatedState(pb.positionMs)
    LaunchedEffect(pb.isPlaying, total, pb.speed) {
        fun at(ms: Float) = if (total > 0) (ms / total).coerceIn(0f, 1f) else 0f
        if (!pb.isPlaying || total <= 0) {
            // 멈춰 있으면 받은 위치 그대로(이동 · 탭 · 끌기도 바로 따라간다)
            snapshotFlow { pos }.collect { fraction = at(it.toFloat()) }
        } else {
            // 재생 중에는 프레임마다 (흐른 시간 × 속도)만큼 직접 전진시킨다. 0.1초마다 들어오는 위치는 어긋남이 작으면
            // 조금씩만 반영해서(뒤로 튀지 않게) 부드럽게 맞추고, 크게 어긋나면(되감기 · 이동) 바로 그 자리로 옮긴다.
            var est = pos.toFloat()
            var last = withFrameNanos { it }
            while (true) {
                val now = withFrameNanos { it }
                est += (now - last) / 1_000_000f * pb.speed
                last = now
                val diff = pos - est
                est = if (kotlin.math.abs(diff) > 400f) pos.toFloat() else est + diff * 0.06f
                fraction = at(est)
            }
        }
    }
    var widthPx by remember { mutableFloatStateOf(1f) }
    fun seekAt(x: Float) { if (total > 0) onSeek((x / widthPx * total).toLong().coerceIn(0L, total)) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val track = RoundedCornerShape(37.dp)
        Box(
            Modifier.fillMaxWidth().height(7.dp).clip(track).background(TodokColors.G2)
                .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(total) { detectTapGestures { o -> seekAt(o.x) } }
                .pointerInput(total) { detectHorizontalDragGestures { change, _ -> seekAt(change.position.x) } },
        ) {
            Box(
                Modifier.fillMaxWidth(fraction).height(7.dp).clip(track)
                    .background(Brush.horizontalGradient(listOf(Color(0xFFFFECE7), TodokColors.CoralPrimary))),
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatMs(pb.positionMs), style = TodokText.TagSmall, color = TodokColors.G4)
            Text(formatMs(total), style = TodokText.TagSmall, color = TodokColors.G4)
        }
    }
}

/** M3-03 불러오기 실패: 헤더 아래 80 비우고 · 우는 캐릭터 160 · 제목 · 설명 · [다시 시도] */
@Composable
private fun LoadFailed(onRetry: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 172.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Image(painterResource(R.drawable.mascot_load_failed), contentDescription = null, modifier = Modifier.size(160.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("편지를 불러오지 못했어요", style = TodokText.EmptyHeading, color = TodokColors.G8, textAlign = TextAlign.Center)
            Text("연결 상태를 확인하고 다시 시도해 주세요", style = TodokText.EmptyBody14, color = Color(0xFF787878), textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(24.dp))
        Box(
            Modifier.clip(RoundedCornerShape(29.333.dp)).background(TodokColors.CoralPrimary)
                .clickable(role = Role.Button, onClick = onRetry)
                .padding(horizontal = 19.556.dp, vertical = 9.778.dp),
        ) { Text("다시 시도", style = TodokText.ChipButton, color = Color.White, maxLines = 1) }
    }
}

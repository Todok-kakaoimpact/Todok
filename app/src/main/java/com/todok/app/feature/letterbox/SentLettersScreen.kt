package com.todok.app.feature.letterbox

import com.todok.app.core.ui.DEBUG_PANELS
import com.todok.app.core.designsystem.TodokToastHost
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.todok.app.BuildConfig
import com.todok.app.R
import com.todok.app.core.audio.AudioPlayer
import com.todok.app.core.audio.PlaybackState
import com.todok.app.core.designsystem.ErrorBox
import com.todok.app.core.designsystem.LoadingBox
import com.todok.app.core.designsystem.StatusBarIcons
import com.todok.app.core.designsystem.TodokColors
import com.todok.app.core.designsystem.TodokText
import com.todok.app.core.ui.CollectMessages
import com.todok.app.core.ui.Load
import com.todok.app.core.ui.PlaybackViewModel
import com.todok.app.core.ui.SecureScreen
import com.todok.app.core.ui.loadCatching
import com.todok.app.core.ui.remainingDetailText
import androidx.compose.foundation.layout.requiredSize
import com.todok.app.core.designsystem.fadeTopEdgeOnScroll
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import com.todok.app.core.designsystem.TodokModal
import com.todok.app.core.ui.userMessage
import com.todok.app.domain.model.ContentStatus
import com.todok.app.domain.model.ErrorCode
import com.todok.app.domain.model.TodokException
import com.todok.app.domain.model.MyLetterRequest
import com.todok.app.domain.model.SentLetter
import com.todok.app.domain.model.ServiceConfig
import com.todok.app.domain.repository.LetterRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

@HiltViewModel
class SentLettersViewModel @Inject constructor(
    private val repo: LetterRepository,
    player: AudioPlayer,
) : PlaybackViewModel(player) {
    private val _sent = MutableStateFlow<Load<List<SentLetter>>>(Load.Loading)
    val sent: StateFlow<Load<List<SentLetter>>> = _sent.asStateFlow()
    private val _requests = MutableStateFlow<Load<List<MyLetterRequest>>>(Load.Loading)
    val requests: StateFlow<Load<List<MyLetterRequest>>> = _requests.asStateFlow()
    private val _selected = MutableStateFlow<String?>(null)
    /** 아래 재생 카드에 올라와 있는(들을) 보낸 편지 */
    val selected: StateFlow<String?> = _selected.asStateFlow()
    private val _bookmarkFull = MutableStateFlow<String?>(null)
    /** 북마크가 30개 차서 "가장 오래된 북마크 1개가 삭제돼요" 동의를 기다리는 보낸 편지 id */
    val bookmarkFull: StateFlow<String?> = _bookmarkFull.asStateFlow()

    /** 보낸 편지를 북마크하거나 해제한다. 북마크하면 북마크 화면의 "나의 목소리"에 들어간다. 30개가 차 있으면 동의 팝업. */
    fun toggleBookmark(s: SentLetter) = launchCatching(onError = { e ->
        if ((e as? TodokException)?.code == ErrorCode.BOOKMARK_FULL) _bookmarkFull.value = s.id else toast(e.userMessage())
    }) {
        repo.setBookmark(s.id, !s.bookmarked)
        reload()
    }

    fun confirmReplaceOldest() = launchCatching {
        val id = _bookmarkFull.value ?: return@launchCatching
        _bookmarkFull.value = null
        repo.setBookmark(id, true, replaceOldest = true)
        reload()
    }

    fun dismissBookmarkFull() { _bookmarkFull.value = null }

    fun reload() {
        viewModelScope.launch {
            _sent.value = loadCatching { repo.sentLetters() }
            _requests.value = loadCatching { repo.myRequests() }
        }
    }

    /** 목록에서 하나를 고르면 재생 카드에 올린다(바로 재생하지는 않는다). */
    fun select(id: String) {
        if (_selected.value == id) return
        _selected.value = id
        launchCatching(onError = { e ->
            // 서버가 회수·반려된 편지를 "사라진 편지"로 답하므로, 편지 상태에 맞는 문구로 바꿔 보여 준다
            _selected.value = null
            val status = (_sent.value as? Load.Success)?.data?.firstOrNull { it.id == id }?.status
            if ((e as? TodokException)?.code == ErrorCode.LETTER_EXPIRED && status != null) toast(
                when (status) {
                    ContentStatus.REJECTED -> "검수를 통과하지 못해 들을 수 없는 편지예요"
                    ContentStatus.REVIEWING -> "아직 확인 중인 편지예요"
                    else -> "내려진 편지라 들을 수 없어요"
                },
            ) else toast(e.userMessage())
        }) {
            val r = repo.open(id)
            player.playUrl(r.streamUrl, autoPlay = false)
        }
    }

    fun clearSelection() { _selected.value = null; pausePlayback() }
}

/**
 * M6 보낸 편지 (연결 화면). [보낸 편지 | 내 요청] 두 탭을 한 화면에 둔다.
 * [initialTab] 0 이면 보낸 편지, 1 이면 내 요청(편지함 위쪽 "답변을 기다리는 중" 카드에서 들어올 때).
 */
@Composable
fun SentLettersScreen(
    onBack: () -> Unit,
    onGoRequestBox: () -> Unit,
    onCompose: () -> Unit,
    initialTab: Int = 0,
    vm: SentLettersViewModel = hiltViewModel(),
) {
    SecureScreen() // 내가 보낸 목소리를 재생하는 화면
    val sent by vm.sent.collectAsStateWithLifecycle()
    val requests by vm.requests.collectAsStateWithLifecycle()
    val selected by vm.selected.collectAsStateWithLifecycle()
    val bookmarkFull by vm.bookmarkFull.collectAsStateWithLifecycle()
    val playback by vm.playback.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    CollectMessages(vm.messages, snackbar)
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.reload() }
    var tab by rememberSaveable { mutableIntStateOf(initialTab) } // 0 보낸 편지, 1 내 요청
    var shownRequest by remember { androidx.compose.runtime.mutableStateOf<MyLetterRequest?>(null) } // 내 요청 카드를 눌러 연 요청 문구
    // 디버그 빌드 전용 시연: 두 탭이 비어 있는 화면(M6-02 · M6-04)을 바로 볼 수 있게 한다
    var demoEmpty by rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    val shownSent: Load<List<SentLetter>> = if (DEBUG_PANELS && demoEmpty) Load.Success(emptyList()) else sent
    val shownRequests: Load<List<MyLetterRequest>> = if (DEBUG_PANELS && demoEmpty) Load.Success(emptyList()) else requests

    // 처음 들어오면 아무것도 고르지 않은 상태다. 사용자가 누른 줄만 재생 카드에 올라온다.
    // 고른 줄이 목록에서 없어지거나 내 요청 탭으로 옮기면 고른 상태를 풀고 재생을 멈춘다.
    val sentList = (shownSent as? Load.Success)?.data.orEmpty()
    LaunchedEffect(tab, sentList.map { it.id }) {
        if (selected != null && (tab != 0 || sentList.none { it.id == selected })) vm.clearSelection()
    }

    Box(Modifier.fillMaxSize()) {
        SentLettersContent(
            sent = shownSent, requests = shownRequests, tab = tab, onTab = { tab = it },
            // 이 목록은 최근 30개만 보여 주므로, 여기서 북마크를 해제해도 편지는 목록에 남는다(안내 팝업이 필요 없다)
            selectedId = selected, onSelect = vm::select, onToggleBookmark = vm::toggleBookmark,
            onOpenRequest = { shownRequest = it },
            playback = playback, onBack = onBack, onToggle = vm::togglePlay, onSeek = vm::seekTo,
            onGoRequestBox = onGoRequestBox, onCompose = onCompose, onRetry = vm::reload,
        )
        TodokToastHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 120.dp))
        // 내 요청 카드를 누르면 요청한 문구를 안내 팝업으로 보여 준다(확인 버튼 하나)
        shownRequest?.let { q ->
            TodokModal(
                title = q.title, body = q.body.ifBlank { "요청한 문구가 없어요" },
                dismissText = null, confirmText = "확인", centered = true,
                onDismiss = { shownRequest = null }, onConfirm = { shownRequest = null },
            )
        }
        if (bookmarkFull != null) TodokModal(
            title = "북마크가 가득 찼어요",
            body = "가장 오래된 북마크 1개가 삭제돼요.\n저장할까요?",
            dismissText = "취소", confirmText = "저장", centered = true,
            onDismiss = vm::dismissBookmarkFull, onConfirm = vm::confirmReplaceOldest,
        )
        if (DEBUG_PANELS) {
            Row(Modifier.align(Alignment.TopCenter).padding(top = 94.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("실제" to false, "비어 있음" to true).forEach { (label, v) ->
                    Text(
                        label, style = TodokText.Hint12Regular, maxLines = 1,
                        color = if (demoEmpty == v) Color.White else Color(0xFF333333),
                        modifier = Modifier.clip(RoundedCornerShape(12.dp))
                            .background(if (demoEmpty == v) Color(0xFF444444) else Color(0xCCFFFFFF))
                            .clickable { demoEmpty = v }
                            .padding(horizontal = 9.dp, vertical = 3.dp),
                    )
                }
            }
        }
    }
}

/**
 * M6 보낸 편지. 피그마 412×955 프레임 그대로: 헤더(y=44, 오른쪽에 n / 30) · [보낸 편지 | 내 요청] 탭(y=112) ·
 * 목록(y=188, 한 줄 80 · 간격 8) · (보낸 편지 탭만) 재생 카드(y=658). 비어 있으면 캐릭터 + 안내 + 버튼.
 */
@Composable
fun SentLettersContent(
    sent: Load<List<SentLetter>>,
    requests: Load<List<MyLetterRequest>>,
    tab: Int,
    onTab: (Int) -> Unit,
    selectedId: String?,
    onSelect: (String) -> Unit,
    onToggleBookmark: (SentLetter) -> Unit,
    onOpenRequest: (MyLetterRequest) -> Unit,
    playback: PlaybackState,
    onBack: () -> Unit,
    onToggle: () -> Unit,
    onSeek: (Long) -> Unit,
    onGoRequestBox: () -> Unit,
    onCompose: () -> Unit,
    onRetry: () -> Unit,
) {
    StatusBarIcons(light = false)
    val topInset = maxOf(44.dp, WindowInsets.statusBars.asPaddingValues().calculateTopPadding())
    val state: Load<Int> = if (tab == 0) when (sent) {
        Load.Loading -> Load.Loading
        is Load.Error -> Load.Error(sent.message)
        is Load.Success -> Load.Success(sent.data.size)
    } else when (requests) {
        Load.Loading -> Load.Loading
        is Load.Error -> Load.Error(requests.message)
        is Load.Success -> Load.Success(requests.data.size)
    }
    val count = (state as? Load.Success)?.data ?: 0
    val now = Instant.now()

    BoxWithConstraints(
        Modifier.fillMaxSize().background(Color.White)
            .background(Brush.verticalGradient(0.424f to Color.White, 1f to TodokColors.CoralLight)),
    ) {
        val k = maxHeight.value / 955f
        val base = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(base.density * k, base.fontScale)) {
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.offset(y = 112.dp)) { SegmentedTabs(tab, onTab, listOf("답장한 편지", "요청한 편지")) }
                when (state) {
                    Load.Loading -> Box(Modifier.fillMaxSize().padding(top = 188.dp)) { LoadingBox() }
                    is Load.Error -> Box(Modifier.fillMaxSize().padding(top = 188.dp)) { ErrorBox(state.message, onRetry) }
                    is Load.Success -> if (count == 0) {
                        if (tab == 0) EmptyBlock(
                            R.drawable.mascot_empty_sent, "아직 답장한 편지가 없어요",
                            "편지 요청함에서 누군가의 부탁에 답할 수 있어요", "편지 요청함 보기", onGoRequestBox,
                        ) else EmptyBlock(
                            R.drawable.mascot_empty_request, "아직 요청한 편지가 없어요",
                            "듣고 싶은 말이 생기면 언제든 요청해 보세요", "듣고 싶은 말 요청하기", onCompose,
                        )
                    } else {
                        // 목록은 이 칸 안에서만 스크롤된다. 보낸 편지 탭은 아래에 재생 카드가 있어 그 위까지.
                        // 탭 바로 아래(y=172)에서 시작하고 첫 줄은 16 아래(y=188)에 놓이며, 스크롤하면 탭 아래 가장자리가 서서히 투명해진다.
                        val listState = rememberLazyListState()
                        LazyColumn(
                            Modifier.offset(y = 172.dp).fillMaxWidth().height(if (tab == 0 && selectedId != null) 478.dp else 716.dp).fadeTopEdgeOnScroll(listState),
                            state = listState,
                            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (tab == 0) {
                                items((sent as Load.Success).data, key = { it.id }) { s ->
                                    val r = s.row(now)
                                    // 공개 중인 편지만 북마크할 수 있다(확인 중 · 비공개 편지는 북마크 버튼이 없다)
                                    ListRow(
                                        s.title, r.info, r.infoColor, r.chip, selected = s.id == selectedId,
                                        bookmarked = if (s.status == ContentStatus.PUBLISHED) s.bookmarked else null,
                                        onBookmark = { onToggleBookmark(s) },
                                    ) { onSelect(s.id) }
                                }
                            } else {
                                items((requests as Load.Success).data, key = { it.id }) { q ->
                                    val r = q.row()
                                    ListRow(q.title, r.info, r.infoColor, r.chip, selected = false) { onOpenRequest(q) } // 누르면 요청한 문구를 보여 준다
                                }
                            }
                        }
                        // 재생 카드는 사용자가 보낸 편지 줄을 눌렀을 때만 나타난다(처음 들어오면 보이지 않는다)
                        if (tab == 0 && selectedId != null) {
                            // 재생 카드(y=658): 흰 바탕 · 모서리 18 · 안쪽 20 · 진행 막대 + 재생 버튼 38
                            Column(
                                Modifier.offset(y = 658.dp).padding(horizontal = 18.dp).fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp)).background(Color.White).padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                LetterProgress(playback, onSeek)
                                Spacer(Modifier.height(10.dp))
                                SmallPlayButton(playback, onToggle)
                            }
                        }
                    }
                }
            }
        }
        // 헤더는 상태바 바로 아래에 실제 크기 그대로
        Row(
            Modifier.padding(top = topInset).fillMaxWidth().height(48.dp).padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconTap(R.drawable.ic_chevron_left, "뒤로", onBack)
            Spacer(Modifier.width(10.dp))
            Text("내 편지 관리", style = TodokText.SheetHeading, color = TodokColors.Ink, maxLines = 1, modifier = Modifier.weight(1f))
            // 보낸 편지는 최근 30개만 보관한다. 내 요청은 글이라 상한이 없어서 개수를 보여주지 않는다.
            if (tab == 0) Text("$count / ${ServiceConfig.SENT_MAX}", style = TodokText.Label13Medium, color = Color(0xFF8C7468), maxLines = 1)
        }
    }
}

/** 한 줄에 그릴 문구와 칩 */
private data class RowUi(val info: String, val infoColor: Color, val chip: Chip)

private enum class Chip(val label: String, val bg: Color, val fg: Color) {
    PUBLIC("공개 중", Color(0xFFEBF4D3), Color(0xFF709E35)),     // Accent_green
    CHECKING("확인 중", Color(0xFFFFF0B6), Color(0xFFC79B32)),   // Sub_yellow
    PRIVATE("비공개", Color(0xFFF5F4F2), Color(0xFFBAB8B5)),     // Gray/G_1 · G_4
    DONE("답장 완료", Color(0xFFEBF4D3), Color(0xFF709E35)),
}

private fun SentLetter.row(now: Instant): RowUi {
    val date = sentAt.atZone(ZoneId.systemDefault())
    val sentOn = "${date.monthValue}/${date.dayOfMonth} 보냄"
    return when {
        status == ContentStatus.PUBLISHED && reactions.isNotEmpty() -> RowUi("응원이 도착했어요", TodokColors.CoralPrimary, Chip.PUBLIC)
        status == ContentStatus.PUBLISHED -> RowUi(sentOn, TodokColors.G4, Chip.PUBLIC)
        status == ContentStatus.REVIEWING -> RowUi("운영팀이 확인하고 있어요", TodokColors.G4, Chip.CHECKING)
        else -> RowUi(sentOn, TodokColors.G4, Chip.PRIVATE)
    }
}

private fun MyLetterRequest.row(): RowUi = when (status) {
    ContentStatus.REVIEWING -> RowUi("운영팀이 확인하고 있어요", TodokColors.G4, Chip.CHECKING)
    ContentStatus.PUBLISHED ->
        if (replyCount > 0) RowUi("답장이 ${replyCount}개 도착했어요", TodokColors.CoralPrimary, Chip.PUBLIC)
        else RowUi(closesAt?.remainingDetailText().orEmpty(), TodokColors.G4, Chip.PUBLIC)
    ContentStatus.COMPLETED -> RowUi("답장을 모두 받았어요", TodokColors.G4, Chip.DONE)
    ContentStatus.REJECTED -> RowUi("이 문구는 올릴 수 없어요", TodokColors.G4, Chip.PRIVATE)
    else -> RowUi("", TodokColors.G4, Chip.PRIVATE)
}

/** 목록 한 줄(List): 높이 80 · 흰 바탕 · 테두리 #EAE9E8 · 모서리 18 · 안쪽 16. 제목 · 안내 문구 · 오른쪽에 상태 칩 */
@Composable
private fun ListRow(
    title: String, info: String, infoColor: Color, chip: Chip, selected: Boolean,
    bookmarked: Boolean? = null, // null 이면 북마크 버튼이 없다
    onBookmark: () -> Unit = {},
    onClick: (() -> Unit)?,
) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier.fillMaxWidth().height(80.dp).clip(shape).background(Color.White)
            // 피그마에는 고른 줄 표시가 없다. 어느 것을 재생 카드에 올렸는지 알 수 있게 테두리만 코랄로 바꾼다(북마크와 같은 방식).
            .border(1.dp, if (selected) TodokColors.CoralPrimary else TodokColors.G2, shape)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.height(46.dp).weight(1f), verticalArrangement = Arrangement.SpaceBetween) {
            Text(title, style = TodokText.Body1SemiBold, color = TodokColors.G8, maxLines = 1)
            Text(info, style = TodokText.BookAuthor, color = infoColor, maxLines = 1)
        }
        // 북마크 버튼(피그마에는 없고 보낸 편지를 북마크에 넣기 위해 추가): 누르면 북마크의 "나의 목소리"에 들어간다
        if (bookmarked != null) {
            Box(Modifier.padding(start = 8.dp).size(24.dp), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.requiredSize(40.dp).clip(CircleShape)
                        .clickable(role = Role.Button, onClickLabel = if (bookmarked) "북마크 해제" else "북마크", onClick = onBookmark),
                )
                Image(
                    painterResource(if (bookmarked) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark_outline),
                    contentDescription = if (bookmarked) "북마크 해제" else "북마크",
                )
            }
        }
        Text(
            chip.label, style = TodokText.Caption1Medium, color = chip.fg, maxLines = 1,
            modifier = Modifier.padding(start = 8.dp).clip(RoundedCornerShape(34.dp)).background(chip.bg).padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

/** 빈 상태: 목록 자리에서 위로 80 비우고 · 캐릭터 160 · 제목(22) · 설명(14) · 24 · 코랄 알약 버튼 */
@Composable
private fun EmptyBlock(image: Int, title: String, body: String, button: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 268.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Image(painterResource(image), contentDescription = null, modifier = Modifier.size(160.dp), contentScale = ContentScale.Crop)
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, style = TodokText.EmptyHeading, color = TodokColors.G8, textAlign = TextAlign.Center)
            Text(body, style = TodokText.EmptyBody14, color = Color(0xFF787878), textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(24.dp))
        Box(
            Modifier.clip(RoundedCornerShape(29.333.dp)).background(TodokColors.CoralPrimary)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 19.556.dp, vertical = 9.778.dp),
        ) { Text(button, style = TodokText.ChipButton, color = Color.White, maxLines = 1) }
    }
}
